# 15 Java集合概念总结

## 1. 集合判空
一句话总结：判断集合是否为空，用 `isEmpty()`，不要用 `size() == 0`。

### 1.1 为什么？
1. 可读性更好：直接表达“是否为空”。
2. 性能不差，有时好得多：多数常用集合的 `size()` 和 `isEmpty()` 都是 O(1)，但有些集合的 `size()` 需要遍历。

注意：`isEmpty()` 不能防 `null`。集合引用可能为 `null` 时，应写 `list == null || list.isEmpty()`。

### 1.2 各实现对比
| 实现 | `isEmpty()` | `size()` |
| --- | --- | --- |
| `ArrayList`、`HashMap` 等 | O(1) | O(1) |
| `ConcurrentLinkedQueue` | 通常接近 O(1) | O(n)，遍历链表 |
| `ConcurrentHashMap` 1.7 | 非空时遇到首个非空 Segment 即返回；为空时需检查所有 Segment | 统计所有 Segment，必要时全部加锁 |
| `ConcurrentHashMap` 1.8 | 调用 `sumCount()` | 调用 `sumCount()` |

### 1.3 ConcurrentLinkedQueue
`isEmpty()` 只需找到第一个有效节点。下面的 `first()` 返回第一个 `item` 不为 `null` 的节点。`item` 为 `null` 表示该节点已被逻辑删除（出队或删除元素时都会出现）。
```java
public boolean isEmpty() { return first() == null; }

Node<E> first() {
    restartFromHead:
    for (;;) {
        for (Node<E> h = head, p = h, q;;) {
            boolean hasItem = (p.item != null);
            if (hasItem || (q = p.next) == null) { // 节点有效，或到达队尾
                updateHead(h, p);                  // 尝试将 head 更新为 p
                return hasItem ? p : null;
            }
            else if (p == q) continue restartFromHead;
            else p = q;                            // p = p.next
        }
    }
}
```

`first()` 会顺带推进 `head`，跳过已失效的节点，所以通常很快找到结果。而 `size()` 必须遍历整个链表：
```java
public int size() {
    int count = 0;
    for (Node<E> p = first(); p != null; p = succ(p))
        if (p.item != null)
            if (++count == Integer.MAX_VALUE)
                break;
    return count;
}
```

并发修改时，`size()` 的结果也不保证准确。

### 1.4 ConcurrentHashMap
- 1.7：元素数量分别保存在各个 Segment 中。`size()` 先尝试不加锁统计，结果不稳定时锁住所有 Segment 再统计。
- 1.8：用 `baseCount` 和 `CounterCell[]` 分散计数更新时的竞争。`size()` 和 `isEmpty()` 都要汇总两者。开销取决于 CounterCell 数量（规模受 CPU 核数限制），与元素个数无关。

```java
final long sumCount() {
    CounterCell[] as = counterCells; CounterCell a;
    long sum = baseCount;
    if (as != null)
        for (int i = 0; i < as.length; ++i)
            if ((a = as[i]) != null)
                sum += a.value;
    return sum;
}
```

并发更新期间，`sumCount()` 得到的是估计值，不是强一致的快照。

## 2. 集合转 Map
一句话总结：`Collectors.toMap()` 的 value 不能为 `null`（会抛 NPE）；key 可能重复时必须提供合并函数。

### 2.1 问题示例
```java
class Person {
    private String name;
    private String phoneNumber;
    // 构造器、getter、setter
}

List<Person> personList = new ArrayList<>();
personList.add(new Person("jack", "18163138123"));
personList.add(new Person("martin", null));

// 抛出 NullPointerException
personList.stream()
    .collect(Collectors.toMap(Person::getName, Person::getPhoneNumber));
```

### 2.2 原因：两条实现路径都拒绝 null
① 两参数版本（JDK 9 及以后的实现）：先用 `Objects.requireNonNull()` 检查 value，再调用 `putIfAbsent()`。key 重复时抛异常。以下为简化逻辑：
```java
K k = keyMapper.apply(element);
V v = Objects.requireNonNull(valueMapper.apply(element));
if (map.putIfAbsent(k, v) != null) {
    // 抛出 IllegalStateException("Duplicate key ...")
}
```

② 带合并函数的版本：内部调用 `Map.merge()`。
```java
BiConsumer<M, T> accumulator
    = (map, element) -> map.merge(keyMapper.apply(element),
                                  valueMapper.apply(element), mergeFunction);
```

`Map` 接口 `merge()` 的默认实现（节选）如下。`HashMap` 重写了该方法，但同样拒绝 `null` value。
```java
default V merge(K key, V value,
        BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
    Objects.requireNonNull(remappingFunction);
    Objects.requireNonNull(value);          // value 为 null 时在此抛 NPE
    V oldValue = get(key);
    V newValue = (oldValue == null) ? value :
               remappingFunction.apply(oldValue, value);
    if (newValue == null) {
        remove(key);
    } else {
        put(key, newValue);
    }
    return newValue;
}
```

```java
public static <T> T requireNonNull(T obj) {
    if (obj == null)
        throw new NullPointerException();
    return obj;
}
```

所以加上合并函数并不能解决 `null` value 问题。

### 2.3 null value 的处理办法
```java
// 1. 过滤掉 null（该条数据不进入 Map）
personList.stream()
    .filter(p -> p.getPhoneNumber() != null)
    .collect(Collectors.toMap(Person::getName, Person::getPhoneNumber));

// 2. 给默认值
personList.stream()
    .collect(Collectors.toMap(Person::getName,
        p -> Objects.requireNonNullElse(p.getPhoneNumber(), "")));

// 3. 需要保留 null：用三参数 collect（重复 key 时后者覆盖前者）
Map<String, String> map = personList.stream().collect(
    HashMap::new,
    (m, p) -> m.put(p.getName(), p.getPhoneNumber()),
    HashMap::putAll);
```

### 2.4 key 冲突的处理
| 业务要求 | 写法 |
| --- | --- |
| key 理应唯一，重复说明数据有错 | 用两参数版本，让它抛 `IllegalStateException` |
| 保留旧值 | `(oldValue, newValue) -> oldValue` |
| 用新值覆盖 | `(oldValue, newValue) -> newValue` |

注意：合并函数返回 `null` 时，该 key 会从 Map 中删除。

## 3. 集合遍历与增删
一句话总结：不要在 foreach 循环里直接对集合做 `add`/`remove`；删除元素用 `Iterator.remove()` 或 `removeIf()`。

### 3.1 原理
遍历集合时，foreach 底层使用 `Iterator`（遍历数组时则是下标循环）。如果直接调用集合自身的 `add`/`remove`，而不是通过迭代器修改，采用 fail-fast 的迭代器可能在后续迭代时检测到结构变更，并抛出 `ConcurrentModificationException`。

以 `ArrayList` 为例：集合用 `modCount` 记录结构修改次数，迭代器保存一份 `expectedModCount`。迭代器在 `next()` 中比较两者，不一致就抛异常。

### 3.2 fail-fast 机制
- fail-fast 集合在迭代期间被结构性修改时，迭代器可能抛出 `ConcurrentModificationException`。
- 它不只发生在多线程中，单线程也会触发。
- 它只是尽力检测错误，不能用来保证程序正确性。

易错点：没抛异常不代表写法正确。
```java
List<Integer> list = new ArrayList<>(Arrays.asList(1, 2, 3));
for (Integer i : list) {
    if (i == 2) list.remove(i); // 删除倒数第二个元素：不抛异常，结果 [1, 3]
}
// 删除 1 或 3 时则会抛 ConcurrentModificationException
```

原因是删除倒数第二个元素后，size 恰好等于游标位置，循环直接结束，最后一个元素被跳过。

### 3.3 正确做法
① `Iterator.remove()`：每次 `next()` 之后最多调用一次。
```java
Iterator<Integer> it = list.iterator();
while (it.hasNext()) {
    if (it.next() % 2 == 0) it.remove();
}
```

② `removeIf()`（Java 8+，最简洁）
```java
List<Integer> list = new ArrayList<>();
for (int i = 1; i <= 10; ++i) {
    list.add(i);
}
list.removeIf(x -> x % 2 == 0);   // 删除所有偶数
System.out.println(list);         // [1, 3, 5, 7, 9]
```

③ 普通 for 循环：要处理下标移动。正序删除会漏掉相邻元素，建议倒序。
```java
// list 为 [1, 2, 2, 3]，删除所有 2
for (int i = list.size() - 1; i >= 0; i--) {
    if (list.get(i) == 2) list.remove(i); // 结果 [1, 3]
}
// 若正序遍历且不修正下标，结果是 [1, 2, 3]
```

④ 选用并发集合

| 集合 | 迭代器特点 |
| --- | --- |
| `CopyOnWriteArrayList` | 基于快照，看不到创建迭代器后的修改；不支持 `Iterator.remove()` |
| `ConcurrentHashMap` | 弱一致性，不抛 `ConcurrentModificationException`；可能看到也可能看不到并发修改 |

### 3.4 并发场景下的加锁
只锁 `Iterator` 对象挡不住其他线程修改集合。以 `Collections.synchronizedXxx()` 返回的同步包装集合为例：遍历时要锁住包装后的集合对象，且所有访问都必须经过该包装器。
```java
List<String> syncList = Collections.synchronizedList(new ArrayList<>());
synchronized (syncList) {
    Iterator<String> it = syncList.iterator();
    while (it.hasNext()) {
        if (it.next().isEmpty()) it.remove();
    }
}
```

Map 的 `keySet()`、`values()` 等视图遍历时，锁的也是同步后的 Map 对象本身。

## 4. 集合去重
一句话总结：利用 Set 元素唯一的特性去重或判断包含，避免用 `List.contains()` 反复遍历。

### 4.1 代码对比
`CollectionUtils` 来自第三方库（如 Spring 或 Apache Commons Collections），不是 JDK 自带类。
```java
// Set 去重
public static <T> Set<T> removeDuplicateBySet(List<T> data) {
    if (CollectionUtils.isEmpty(data)) {
        return new HashSet<>();
    }
    return new HashSet<>(data);
}

// List 去重
public static <T> List<T> removeDuplicateByList(List<T> data) {
    if (CollectionUtils.isEmpty(data)) {
        return new ArrayList<>();
    }
    List<T> result = new ArrayList<>(data.size());
    for (T current : data) {
        if (!result.contains(current)) {
            result.add(current);
        }
    }
    return result;
}
```

### 4.2 核心差别：contains() 的实现
`HashSet`：委托给内部 `HashMap` 的 `containsKey()`，按哈希值定位。
```java
private transient HashMap<E,Object> map;

public boolean contains(Object o) {
    return map.containsKey(o);
}
```

`ArrayList`：逐个比较元素（以下为 JDK 8 源码，新版本内部结构不同，但仍是线性查找）。
```java
public boolean contains(Object o) {
    return indexOf(o) >= 0;
}

public int indexOf(Object o) {
    if (o == null) {
        for (int i = 0; i < size; i++)
            if (elementData[i] == null)
                return i;
    } else {
        for (int i = 0; i < size; i++)
            if (o.equals(elementData[i]))
                return i;
    }
    return -1;
}
```

### 4.3 复杂度
| 方式 | 单次 `contains` | N 个元素去重 |
| --- | --- | --- |
| `HashSet` | 平均 O(1)，哈希冲突严重时退化 | 平均 O(N) |
| `ArrayList` | O(N) | 最坏 O(N²) |

JDK 8 起，冲突严重的桶在满足条件时会转为红黑树。key 可比较时，查找可保持 O(log N)。

### 4.4 使用要点
- 自定义对象去重，必须正确重写 `equals()` 和 `hashCode()`。
- `HashSet` 不保证顺序。要保留首次出现的顺序，用下面的写法：

```java
List<T> a = new ArrayList<>(new LinkedHashSet<>(data));
List<T> b = data.stream().distinct().collect(Collectors.toList());
```

## 5. 集合转数组
一句话总结：用 `toArray(T[] array)`，传入类型匹配、长度为 0 的空数组，例如 `new String[0]`。

### 5.1 两种方法的区别
| 方法 | 返回类型 |
| --- | --- |
| `toArray()` | `Object[]` |
| `toArray(T[] a)` | 与参数数组的运行时类型相同 |

示例：
```java
String[] s = {"dog", "lazy", "a", "over", "jumps", "fox", "brown", "quick", "A"};
List<String> list = Arrays.asList(s);
Collections.reverse(list);   // 同时会反转原数组 s

// s = list.toArray();       // 编译错误：Object[] 不能赋给 String[]
s = list.toArray(new String[0]);
```

### 5.2 为什么传长度为 0 的数组
- `new String[0]` 相当于类型模板，告诉方法要返回哪种数组。容量不够时，方法会创建同类型的新数组。
- 在现代 JVM（HotSpot）上，它通常不比预先按 `size()` 分配慢，有时更快。详见 Arrays of Wisdom of the Ancients。
- 如果传入的数组足够大，元素会直接写入该数组。有空余时，紧随末尾元素的位置会被置为 `null`：

```java
List.of("a").toArray(new String[]{"x", "y", "z"}); // [a, null, z]
```

- 数组类型装不下集合元素时，抛出 `ArrayStoreException`。
- Java 11+ 还可以写 `list.toArray(String[]::new)`。

## 6. 数组转集合
一句话总结：`Arrays.asList()` 返回由原数组支撑的固定大小列表，不能增删；需要可变列表时用 `new ArrayList<>(Arrays.asList(...))`。

### 6.1 基本用法
```java
String[] myArray = {"Apple", "Banana", "Orange"};
List<String> list1 = Arrays.asList(myArray);

// 元素内容相同；区别是 list1 与 myArray 共享数据
List<String> list2 = Arrays.asList("Apple", "Banana", "Orange");
```

源码如下。这里的 `ArrayList` 是 `Arrays` 的内部类。该列表可序列化，并实现了 `RandomAccess`。
```java
public static <T> List<T> asList(T... a) {
    return new ArrayList<>(a);
}
```

数据双向影响：`list1.set()` 会改原数组，改原数组也会反映到 `list1`。

### 6.2 坑 1：基本类型数组不会展开
```java
int[] myArray = {1, 2, 3};
List myList = Arrays.asList(myArray);
System.out.println(myList.size());   // 1
System.out.println(myList.get(0));   // 类似 [I@1b6d3586（类型名@哈希值，不是内存地址）
System.out.println(myList.get(1));   // 抛 ArrayIndexOutOfBoundsException

int[] array = (int[]) myList.get(0);
System.out.println(array[0]);        // 1
```

泛型参数 `T` 只能是引用类型。因此整个 `int[]` 被当作一个元素。改用包装类型数组即可：
```java
Integer[] myArray = {1, 2, 3};
```

### 6.3 坑 2：不能增删元素
```java
List<Integer> myList = Arrays.asList(1, 2, 3);
myList.add(4);      // UnsupportedOperationException
myList.remove(1);   // UnsupportedOperationException
myList.clear();     // UnsupportedOperationException（非空列表）
System.out.println(myList.getClass()); // class java.util.Arrays$ArrayList
```

它不是 `java.util.ArrayList`。这个内部类继承 `AbstractList`，没有重写增删方法。它重写的方法包括 `get`、`set`、`indexOf`、`contains`、`forEach`、`replaceAll`、`sort` 等：
```java
private static class ArrayList<E> extends AbstractList<E>
        implements RandomAccess, java.io.Serializable {
    // 省略字段和方法体
    public E get(int index) { ... }
    public E set(int index, E element) { ... }
    public int indexOf(Object o) { ... }
    public boolean contains(Object o) { ... }
    public void forEach(Consumer<? super E> action) { ... }
    public void replaceAll(UnaryOperator<E> operator) { ... }
    public void sort(Comparator<? super E> c) { ... }
}
```

`AbstractList` 的相关实现决定了异常来源：
```java
public E remove(int index) {
    throw new UnsupportedOperationException();
}
public boolean add(E e) {
    add(size(), e);
    return true;
}
public void add(int index, E element) {
    throw new UnsupportedOperationException();
}
public void clear() {
    removeRange(0, size());
}
protected void removeRange(int fromIndex, int toIndex) {
    ListIterator<E> it = listIterator(fromIndex);
    for (int i = 0, n = toIndex - fromIndex; i < n; i++) {
        it.next();
        it.remove();   // 最终调用 remove(int)，抛异常
    }
}
```

### 6.4 数组转 List 的 6 种方法
#### 6.4.1 手动实现工具方法（JDK 1.5+）
```java
static <T> List<T> arrayToList(final T[] array) {
    final List<T> l = new ArrayList<T>(array.length);
    for (final T s : array) {
        l.add(s);
    }
    return l;
}

Integer[] myArray = {1, 2, 3};
System.out.println(arrayToList(myArray).getClass()); // class java.util.ArrayList
```

#### 6.4.2 最简便：包一层 ArrayList
```java
List<String> list = new ArrayList<>(Arrays.asList("a", "b", "c"));
```

#### 6.4.3 Java 8 Stream（适合需要继续做流处理，或转换基本类型数组）
```java
Integer[] a1 = {1, 2, 3};
List<Integer> l1 = Arrays.stream(a1).collect(Collectors.toList());

int[] a2 = {1, 2, 3};
List<Integer> l2 = Arrays.stream(a2).boxed().collect(Collectors.toList()); // boxed() 装箱
```

`Collectors.toList()` 不保证返回类型和可变性。必须可变时，用 `Collectors.toCollection(ArrayList::new)`。

#### 6.4.4 Guava
```java
// 不可变列表，元素不能为 null
List<String> il1 = ImmutableList.of("string", "elements");   // 来自可变参数
List<String> il2 = ImmutableList.copyOf(aStringArray);       // 来自数组

// 可变列表
List<String> l1 = Lists.newArrayList(anotherListOrCollection); // 来自集合
List<String> l2 = Lists.newArrayList(aStringArray);            // 来自数组
List<String> l3 = Lists.newArrayList("or", "string", "elements");
```

#### 6.4.5 Apache Commons Collections
```java
List<String> list = new ArrayList<>();
CollectionUtils.addAll(list, aStringArray);
```

#### 6.4.6 Java 9 的 List.of()（不可修改）
```java
Integer[] array = {1, 2, 3};
List<Integer> list = List.of(array);
// list.add(4);      // UnsupportedOperationException
// list.set(0, 4);   // UnsupportedOperationException

List<Integer> mutableList = new ArrayList<>(list);
mutableList.add(4);      // [1, 2, 3, 4]
mutableList.set(0, 5);   // [5, 2, 3, 4]
```

传入基本类型数组时，`List.of()` 同样把整个数组当作一个元素。

### 6.5 Arrays.asList() 与 List.of() 对比
| 特性 | `Arrays.asList()` | `List.of()` |
| --- | --- | --- |
| add / remove | 不支持 | 不支持 |
| set 替换元素 | 支持 | 不支持 |
| null 元素 | 允许 | 不允许，创建时抛 NPE |
| 修改原数组是否影响列表 | 影响 | 不影响 |