# 06 Java 泛型

## 1. 什么是泛型？有什么作用？
一句话：泛型就是“参数化类型”——把类型当作参数传入类、接口或方法，让编译器在编译期做类型检查，并自动插入强制类型转换。

### 1.1 详细解释
- 泛型（Generics）在 JDK 5 引入。以下行为如无特别说明以 Java 8 为准，涉及新版本的差异会单独标注。
- `ArrayList<Person> persons = new ArrayList<>()` 指明该集合只能放 Person，放入其他类型在编译期就报错。
- `ArrayList<E> extends AbstractList<E>` 说明类型参数会沿继承链传递：`ArrayList<Person>` 中 `E = Person`，所以 `get()` 的返回类型就是 `Person`。
- 原生 `List` 的 `get()` 返回 `Object`，需要手动强转；用泛型后，编译器在调用处自动插入 `checkcast` 指令完成转换。

```java
// JDK 5 之前：原生类型
List list = new ArrayList();
list.add("abc");
list.add(123);                    // 编译通过，埋下隐患
String s = (String) list.get(1);  // 运行期 ClassCastException

// 使用泛型
List<String> list2 = new ArrayList<>();
list2.add("abc");
// list2.add(123);                // 编译错误，问题提前暴露
String s2 = list2.get(0);         // 无需手写强转，编译器自动插入 checkcast
```

| 作用 | 说明 |
| --- | --- |
| 编译期类型安全 | 类型错误从运行期的 `ClassCastException` 提前为编译错误 |
| 消除强制转换 | 转换由编译器自动插入，代码更简洁 |
| 代码复用 | 一套算法适用于多种类型，如 `Collections.sort`、`Comparator<T>` |
| 可读性 | API 自描述：`Map<String, List<Order>>` 一眼看出存什么 |

语法的版本演进：

| 版本 | 变化 | 示例 |
| --- | --- | --- |
| JDK 5 | 引入泛型 | `List<String> l = new ArrayList<String>();` |
| JDK 7 | 菱形语法 `<>`，由编译器推断类型实参 | `List<String> l = new ArrayList<>();` |
| JDK 8 | 目标类型推断增强，方法实参位置也能推断 | `print(Collections.emptyList());` |
| JDK 9 | 匿名内部类也可用 `<>`（JEP 213） | `Comparator<String> c = new Comparator<>() {…};` |
| JDK 10 | 局部变量类型推断 `var`（此时右侧必须写明类型实参） | `var l = new ArrayList<String>();` |

注意：var l = new ArrayList<>(); 会推断为 ArrayList<Object>，失去类型约束。


## 2. 泛型的使用方式有哪几种？
一句话：三种——泛型类、泛型接口、泛型方法；区别在于类型参数声明在哪里、作用域多大、何时确定。

| 方式 | 声明位置 | 类型参数作用域 | 类型何时确定 |
| --- | --- | --- | --- |
| 泛型类 | 类名后 `class Generic<T>` | 整个类的实例成员（不含 `static`） | 创建对象时 `new Generic<Integer>(…)` |
| 泛型接口 | 接口名后 `interface Generator<T>` | 整个接口 | 实现类指定，或实现类继续保留 `T` |
| 泛型方法 | 返回值前 `<E> void f(E e)` | 仅该方法 | 每次调用时由实参推断 |

### 2.1 泛型类

> 这里T 可以是任意标识符，习惯上：T=Type，E=Element，K=Key，V=Value，R=Result

```java
public class Generic<T> {
    private T key;

    public Generic(T key) {
        this.key = key;
    }

    public T getKey() {          // 这不是泛型方法，只是使用了类的 T
        return key;
    }
}

Generic<Integer> g1 = new Generic<Integer>(123456);
Generic<Integer> g2 = new Generic<>(123456);   // JDK 7+：菱形推断
Generic raw = new Generic(123456);              // 原生类型：能编译，有 unchecked 警告
```

说明：实例化时类型实参可以显式写出，也可以用 <> 由编译器推断；完全不写则成为原生类型，失去类型检查，但只产生警告、不报错。

### 2.2 泛型接口
```java
public interface Generator<T> {
    T method();
}

// 实现方式一：不指定类型，实现类本身也是泛型类
class GeneratorImpl<T> implements Generator<T> {
    @Override
    public T method() {
        return null;
    }
}

// 实现方式二：指定具体类型，方法签名中的 T 全部替换为 String
class StringGenerator implements Generator<String> {
    @Override
    public String method() {
        return "hello";
    }
}
```

典型例子：Comparable<T>、Comparator<T>、Function<T, R>、Supplier<T>。

### 2.3 泛型方法
判断标准：返回值前面有 <E> 声明的才是泛型方法；只是用到类上 T 的方法不是。

```java
public static <E> void printArray(E[] inputArray) {
    for (E element : inputArray) {
        System.out.printf("%s ", element);
    }
    System.out.println();
}

// 创建不同类型数组：Integer 和 String
Integer[] intArray = {1, 2, 3};
String[] stringArray = {"Hello", "World"};
printArray(intArray);                  // E 推断为 Integer
printArray(stringArray);               // E 推断为 String
MyUtil.<String>printArray(stringArray); // 显式指定类型实参（type witness）

int[] primitives = {1, 2, 3};
// printArray(primitives);             // 编译错误：int[] 不是 E[]，E 只能是引用类型
```

要点：
- 静态方法不能使用类上声明的 `T`，想用泛型必须自己声明 `<T>`。
- 泛型方法的 `<E>` 与所在类的 `<T>` 互相独立，同名时方法的会遮蔽类的，应避免同名。
- 泛型方法同样可以加边界：`public static <T extends Comparable<? super T>> T max(List<T> list)`。

## 3. 项目中哪里用到了泛型？
一句话：统一返回体 `CommonResult<T>`、通用工具类 `ExcelUtil<T>`、通用 DAO/Service 基类，以及框架 API（Spring、MyBatis-Plus、Jackson）中处处都是泛型。

### 3.1 统一返回结果 `CommonResult<T>`
data 的类型随接口变化，用 T 动态指定。

```java
public class CommonResult<T> {
    private int code;
    private String message;
    private T data;

    public static <T> CommonResult<T> success(T data) {   // 静态泛型方法自己声明 <T>
        CommonResult<T> r = new CommonResult<>();
        r.code = 200;
        r.message = "success";
        r.data = data;
        return r;
    }
}

// Controller
public CommonResult<UserVO> getUser(Long id) { … }
public CommonResult<List<OrderVO>> listOrders() { … }
```

### 3.2 Excel 处理类 `ExcelUtil<T>`
动态指定导出的数据类型。构造时要传 `Class<T>`，这正是擦除的直接后果——运行期拿不到 T，只能显式把 `Class` 对象传进来，才能反射读取字段和注解、创建实例。

```java
public class ExcelUtil<T> {
    private final Class<T> clazz;
    public ExcelUtil(Class<T> clazz) { this.clazz = clazz; }

    public void export(List<T> list, OutputStream out) {
        for (Field f : clazz.getDeclaredFields()) { /* 读取 @Excel 注解，生成表头 */ }
    }
}
new ExcelUtil<>(UserExportDTO.class).export(users, out);
```

### 3.3 集合工具类
参考 `java.util.Collections` 的签名设计，下面这些签名会在第十节 PECS 中再解释。

| 方法 | JDK 中的签名 |
| --- | --- |
| sort | `<T extends Comparable<? super T>> void sort(List<T> list)` |
| binarySearch | `<T> int binarySearch(List<? extends Comparable<? super T>> list, T key)` |
| copy | `<T> void copy(List<? super T> dest, List<? extends T> src)` |
| max | `<T extends Object & Comparable<? super T>> T max(Collection<? extends T> coll)` |

### 3.4 框架里常见的泛型
| 场景 | 例子 |
| --- | --- |
| Spring MVC 返回 | `ResponseEntity<T>` |
| Spring Data 通用 DAO | `JpaRepository<T, ID>` |
| MyBatis-Plus 通用 Mapper/Service | `BaseMapper<T>`、`IService<T>`、`Page<T>` |
| 带泛型的反序列化 | Jackson `TypeReference<T>`、Spring `ParameterizedTypeReference<T>`（原理见第四节） |
| JDK 函数式与容器 | `Optional<T>`、`Function<T, R>`、`CompletableFuture<T>` |


## 4. 什么是泛型擦除机制？为什么要擦除？
一句话：Java 泛型只存在于编译期——编译器先做类型检查，再把类型参数替换为它的边界（无界则为 `Object`），并插入强转和桥方法；运行期对象不携带类型实参。这样做是为了与 JDK 5 之前的类库和字节码保持二进制兼容。

### 4.1 编译器做了什么（按顺序）
1. 类型检查：按源码中的泛型信息检查赋值、调用是否合法（所有泛型编译错误都在这一步产生，早于擦除）。
2. 擦除类型参数：把 `T` 替换为其最左边界；无界为 `Object`。参数化类型 `List<String>` 擦除为原生类型 `List`。
3. 插入强制转换：在取值处插入 `checkcast`，例如 `String s = list.get(0)` 变成 `String s = (String) list.get(0)`。
4. 生成桥方法：在子类中生成合成方法保持多态（见第五节）。

| 源码 | 擦除后 |
| --- | --- |
| `T` | `Object` |
| `T extends Number` | `Number` |
| `T extends Comparable<T> & Serializable` | `Comparable`（取最左边界） |
| `List<String>`、`List<Integer>` | 同为 `List` |
| `Map<K, List<V>>` | `Map` |

注意：擦除是编译期一次性、静态完成的，运行期不存在“擦除”这个动作。

### 4.2 为什么要擦除
- 迁移兼容：泛型是 JDK 5 才加的。擦除后 `List<String>` 与老代码中的 `List` 是同一个类，老的 class 文件、老类库无需重新编译就能和新代码互相调用，JVM 也不需要修改。
- 不产生代码膨胀：所有参数化类型共享一份字节码（对比 C++ 模板会为每个类型生成一份代码）。
- 代价：运行期拿不到类型实参，于是有了第六节的种种限制（对比 C# 是具化泛型，运行期保留类型）。

### 4.3 擦除后还剩下什么
准确说法：擦除的是对象实例和局部变量上的类型实参；类、字段、方法的声明上的泛型信息会以 Signature 属性保留在 class 文件中，可通过反射读取。

| 反射 API | 返回 |
| --- | --- |
| `Class.getGenericSuperclass()` | 父类的 `ParameterizedType`，如 `Base<User>` |
| `Field.getGenericType()` | 字段声明的泛型类型，如 `List<String>` |
| `Method.getGenericReturnType()` | 方法返回的泛型类型 |

这就是 Jackson TypeReference、Gson TypeToken、Spring ParameterizedTypeReference 的原理（“超类型令牌”）：用匿名子类把类型实参写进父类声明里，再从 getGenericSuperclass() 读出来。

```java
abstract class TypeRef<T> {
    final Type type = ((ParameterizedType) getClass().getGenericSuperclass())
                          .getActualTypeArguments()[0];
}

Type t = new TypeRef<List<String>>() {}.type;   // 注意末尾的 {}：匿名子类
System.out.println(t);                           // java.util.List<java.lang.String>

// 实际应用
List<User> users = objectMapper.readValue(json, new TypeReference<List<User>>() {});
```

### 4.4 示例一：通过反射绕过编译期检查
```java
public static void main(String[] args) throws Exception {   // getDeclaredMethod/invoke 会抛受检异常
    List<Integer> list = new ArrayList<>();
    list.add(12);
    // list.add("a");          // 1. 编译期直接添加会报错

    Class<? extends List> clazz = list.getClass();
    Method add = clazz.getDeclaredMethod("add", Object.class); // 擦除后 add(E) 就是 add(Object)
    add.invoke(list, "kl");    // 2. 运行期通过反射添加，可以成功

    System.out.println(list);   // [12, kl]
    Integer x = list.get(1);    // 运行期 ClassCastException：String 不能转 Integer
}
```

要点：反射能成功，正说明运行期的 ArrayList 只认 Object。这种“集合里混进了错误类型”的状态叫堆污染（heap pollution），错误会延迟到取值时编译器插入的 `checkcast` 处才暴露。`println(list)` 不报错，是因为它只调用 `toString()`，没有转成 Integer。

### 4.5 示例二：擦除后签名相同，不能重载
```java
public void print(List<String> list)  { }
public void print(List<Integer> list) { }
```

编译错误：`name clash: print(List<String>) and print(List<Integer>) have the same erasure`。
原因：两者擦除后都是 `print(List)`，在 class 文件中是同一个方法签名。

### 4.6 既然要擦除，为什么还要用泛型？用 Object 不行吗？
这题实际在考泛型的作用：

| 对比项 | 泛型 | 直接用 Object |
| --- | --- | --- |
| 类型检查 | 编译期检查，放错类型直接报错 | 没有检查，错误到运行期才暴露 |
| 强制转换 | 编译器自动插入 | 每次取值手写，啰嗦且易错 |
| 可读性 | `List<Order>` 自描述 | 只能靠注释或变量名 |
| 约束能力 | 可以加边界，如 `<T extends Comparable<? super T>>`，方法体内可直接调用 `compareTo` | 无法约束，需要先强转 |

术语：`<T extends Comparable<? super T>>` 这类写法叫有界类型参数（bounded type parameter）；不要写原生 `Comparable`，否则会丢失类型检查。“自限定（递归）类型”指的是 `class Enum<E extends Enum<E>>` 这种类型参数出现在自身边界里的写法。


## 5. 什么是桥方法？
一句话：桥方法（Bridge Method）是编译器在子类中自动生成的合成方法：子类重写了泛型父类的方法后，擦除会让两者签名不一致，桥方法补上擦除后的签名并转调子类方法，从而保证多态。

源码（自己写的）：

```java
class Node<T> {
    public T data;
    public Node(T data) { this.data = data; }
    public void setData(T data) {          // 擦除后：setData(Object)
        System.out.println("Node.setData");
        this.data = data;
    }
}

class MyNode extends Node<Integer> {
    public MyNode(Integer data) { super(data); }

    @Override
    public void setData(Integer data) {     // 源码层面是重写
        System.out.println("MyNode.setData");
        super.setData(data);
    }
}
```

编译后 MyNode 的等价代码：

```java
class MyNode extends Node {
    // 编译器生成的桥方法（ACC_BRIDGE | ACC_SYNTHETIC），不是手写的
    public void setData(Object data) {
        setData((Integer) data);            // 强转后转调真正的实现
    }

    public void setData(Integer data) {
        System.out.println("MyNode.setData");
        super.setData(data);
    }
}
```

为什么需要：
1.  擦除后父类方法是 setData(Object)，子类方法是 setData(Integer)。
2.  JVM 按“方法名 + 参数描述符”判断重写，两者描述符不同，在字节码层面只是重载，不构成重写。
3.  若没有桥方法，Node<Integer> n = new MyNode(1); n.setData(2); 会调用 Node.setData(Object)，多态失效。
4.  桥方法 setData(Object) 真正重写了父类方法，再转调子类的 setData(Integer)，多态得以保持。

副作用：桥方法中的强转可能抛异常。

```java
MyNode mn = new MyNode(5);
Node n = mn;            // 原生类型，unchecked 警告
n.setData("Hello");     // 调用桥方法 setData(Object) → (Integer) "Hello" → ClassCastException
```

其他会生成桥方法的场景：
- 实现泛型接口，最常见：`class Person implements Comparable<Person> { public int compareTo(Person o) {…} }` 会生成桥方法 `compareTo(Object)`。
- 协变返回类型（JDK 5 起）：子类重写方法时把返回值从 Object 改为更具体的类型，也会生成桥方法。

如何验证： javap -c -v MyNode.class 可以看到带 ACC_BRIDGE, ACC_SYNTHETIC 标志的 setData(java.lang.Object)；反射中 Method.isBridge() 返回 true。用反射遍历方法做 AOP、注解解析时，常需要过滤桥方法（Spring 中有 BridgeMethodResolver）。


## 6. 泛型有哪些限制？为什么？
一句话：绝大多数限制都源于类型擦除——运行期不知道 `T` 是什么，所以凡是“需要在运行期知道具体类型”的操作（new、instanceof、数组、catch、static 共享）都不能直接对 `T` 做。

| # | 限制 | 编译错误示例 | 原因 | 替代做法 |
| --- | --- | --- | --- | --- |
| 1 | 类型实参不能是基本类型 | `List<int>` | 擦除后为 Object 或边界，基本类型不是引用类型 | 用包装类 `List<Integer>`；数值密集场景用 `IntStream`、`int[]` |
| 2 | 不能 `new T()` | `T t = new T();` | 运行期不知道 T，也无法保证有无参构造 | 传 `Class<T>` 后 `clazz.getDeclaredConstructor().newInstance()`，或传 `Supplier<T>` |
| 3 | 不能 `new T[n]` | `T[] arr = new T[10];` | 创建数组时 JVM 必须知道元素类型 | `Array.newInstance(clazz, n)`；或 `(T[]) new Object[n]`（ArrayList 内部做法，但不要把这个数组暴露给外部） |
| 4 | 不能创建参数化类型的数组 | `new List<String>[10]` | 数组是协变的，且运行期靠元素类型做 `ArrayStoreException` 检查；泛型不可具化，放开会让这项检查失效 | `List<?>[]` 合法；更推荐 `List<List<String>>` |
| 5 | 不能对类型实参做 `instanceof` | `obj instanceof List<String>`、`obj instanceof T` | 运行期没有类型实参可比较 | `obj instanceof List<?>`；JDK 16+ 见下方更新 |
| 6 | `getClass()` 区分不了类型实参 | — | `List<String>` 与 `List<Integer>` 都得到 `ArrayList.class` | 需要区分时自己保存 `Class<T>` 或 `Type` |
| 7 | `static` 上下文不能用类的 T | `static T instance;` | 静态成员属于类，被所有参数化（`Box<String>`、`Box<Integer>`）共享，T 却随实例变化 | 静态泛型方法自己声明 `<T>` |
| 8 | 不能同时实现同一泛型接口的两种参数化 | `class A implements Comparable<A>, Comparable<B>` | JLS 禁止；擦除后是同一接口，两个桥方法 `compareTo(Object)` 签名冲突 | 拆成不同的 `Comparator` 对象 |
| 9 | 泛型类不能继承 Throwable，不能 `catch (T e)` | `class MyEx<T> extends Exception` | catch 在运行期按异常类型匹配，擦除后无法区分 | `throws T` 合法：`<T extends Exception> void f() throws T` |
| 10 | 擦除后签名相同的方法不能重载 | `print(List<String>)` 与 `print(List<Integer>)` | 擦除后都是 `print(List)` | 改用不同方法名 |
| 11 | 不能写 `T.class` | `Class<T> c = T.class;` | 类字面量需要运行期具体类 | 由调用方传入 `Class<T>` |

限制 4 的反例（为什么不能允许泛型数组）：

```java
Object[] arr = new Integer[1];
arr[0] = "a";                       // 运行期 ArrayStoreException：数组知道自己是 Integer[]

// 假设允许：
List<String>[] lsa = new List<String>[1];  // 实际不能编译
Object[] oa = lsa;
oa[0] = List.of(1);                 // 运行期只看到 List，检查通过 → 堆污染
String s = lsa[0].get(0);           // 到这里才 ClassCastException
```

可变参数 T... 本质也是泛型数组，所以编译器会给出 "possible heap pollution" 警告；确认方法内不会写入该数组时，可用 @SafeVarargs 抑制（如 List.of、Arrays.asList）。

限制 2、3 的标准写法：

```java
public static <T> T create(Class<T> clazz) throws ReflectiveOperationException {
    return clazz.getDeclaredConstructor().newInstance();   // Class.newInstance() 自 JDK 9 起已废弃
}

public static <T> T create(Supplier<T> supplier) {
    return supplier.get();                                 // create(ArrayList::new)
}

@SuppressWarnings("unchecked")
public static <T> T[] newArray(Class<T> clazz, int n) {
    return (T[]) Array.newInstance(clazz, n);              // 真正的 T[]，运行期类型正确
}
```

JDK 16 更新（JEP 394）： 如果编译器能证明这次 instanceof 不需要未检查转换，就允许参数化类型：

```java
List<Integer> list = new ArrayList<>();
if (list instanceof ArrayList<Integer> al) { … }   // JDK 16+ 合法：静态类型已经保证了 Integer

Object obj = list;
// if (obj instanceof List<Integer>) { … }          // 仍然非法：无法从 Object 证明元素类型
```

关于基本类型： 截至目前正式发布的 JDK，泛型仍不支持基本类型；OpenJDK 的 Valhalla 项目在推进值类型和泛型特化，尚未成为正式特性。

## 7. 编译判断题（泛型）
### 7.1 题 1：`Algorithm.max` 能否编译？
```java
public final class Algorithm {
    public static <T> T max(T x, T y) {
        return x > y ? x : y;
    }
}
```

结论：不能编译。
原因： > 只能用于数值基本类型（及可拆箱的包装类），而 T 是一个未知的引用类型变量，编译期类型检查阶段就会报错：bad operand types for binary operator '>'。这与擦除无关——类型检查发生在擦除之前。
正确写法：用有界类型参数限定 T 可比较，再调用 compareTo。

```java
public static <T extends Comparable<? super T>> T max(T x, T y) {
    return x.compareTo(y) >= 0 ? x : y;
}
```

这里用 Comparable<? super T> 而不是 Comparable<T>，是为了支持“父类实现了 Comparable、子类直接继承”的情况。例如 java.sql.Timestamp 继承 java.util.Date，而 Date implements Comparable<Date>。
### 7.2 题 2：`Singleton<T>` 能否编译？
```java
public class Singleton<T> {
    public static T getInstance() {
        if (instance == null)
            instance = new Singleton<T>();
        return instance;
    }
    private static T instance = null;
}
```

结论：不能编译。 共有两类错误：
1.  静态上下文引用类的类型参数：static T instance 和静态方法的返回类型 T 都报 non-static type variable T cannot be referenced from a static context。静态成员属于类，只有一份，而 Singleton<String> 与 Singleton<Integer> 的 T 不同，无法确定它是哪一个。
2.  类型不匹配：即使不看错误 1，instance = new Singleton<T>() 也是把 Singleton<T> 赋给 T 类型变量，类型不匹配。
可编译的写法（与 `Collections.emptyList()` 同思路）：静态方法自己声明 `<T>`，所有参数化共享一个实例。只有当实例不依赖 T（如不可变、无状态）时这种强转才安全。

```java
public class Singleton<T> {
    private static final Singleton<?> INSTANCE = new Singleton<>();
    private Singleton() {}

    @SuppressWarnings("unchecked")
    public static <T> Singleton<T> getInstance() {
        return (Singleton<T>) INSTANCE;
    }
}

Singleton<String> s = Singleton.getInstance();   // T 由目标类型推断为 String
```

## 8. 什么是通配符？`?` 和 `T` 有什么区别？
一句话：泛型是不变的（`List<Integer>` 不是 `List<Number>` 的子类型），通配符 `?` 在使用处提供协变（`? extends`）和逆变（`? super`），让一个方法能接收一族参数化类型。

### 8.1 为什么需要通配符
```java
Integer i = 1;
Number n = i;                         // OK：Integer 是 Number 的子类型

List<Integer> ints = new ArrayList<>();
// List<Number> nums = ints;          // 编译错误：泛型不变
List<? extends Number> nums = ints;   // OK：通配符提供协变

// 对比：数组是协变的，代价是运行期才报错
Number[] arr = new Integer[1];
arr[0] = 1.0;                         // ArrayStoreException
```

如果 List<Integer> 能赋给 List<Number>，就可以往里放 Double，破坏类型安全，所以泛型设计成不变，需要灵活性时由通配符显式声明。

| 写法 | 含义 |
| --- | --- |
| `<?>` | 任意类型 |
| `<? extends Person>` | Person 或其子类型（含 Person 本身） |
| `<? super Manager>` | Manager 或其父类型（含 Manager 本身） |

### 8.2 `?` 与 `T` 的区别
| 维度 | T（类型参数） | ?（通配符） |
| --- | --- | --- |
| 本质 | 声明一个类型变量，可以多次引用 | 类型实参位置上“某个未知类型” |
| 出现位置 | 类、接口、方法的声明 `<T>` | 参数化类型的实参：形参、字段、局部变量、返回值 |
| 能否单独作为类型 | 可以：`T x;` | 不可以：`? x;` 非法；但 `List<?> list;` 合法 |
| 约束多个参数类型一致 | 可以：`<T> void f(List<T> a, List<T> b)` | 不可以：两个 `?` 互相独立 |
| 上界 | `T extends A & B`，可多个 | `? extends A`，只能一个 |
| 下界 | 不支持（`T super X` 非法） | 支持 `? super X` |
| 写入集合 | `List<T>` 可以 `add(T)` | `List<?>` 只能 `add(null)` |
| 编译器处理 | 擦除为最左边界或 Object | 在使用处被“捕获”为一个具体但未知的类型（报错信息里的 CAP#1） |

注意：`List<?> list` 就是用通配符声明变量；`?` 不能做的是脱离参数化类型、单独充当一个类型。

怎么选（Effective Java 第 31 条）：如果类型参数在方法签名中只出现一次，就用通配符代替；需要在多个参数或参数与返回值之间建立类型关系时用 T。返回值尽量不用通配符，否则调用方也必须处理通配符。

```java
// 用 T：参数和返回值之间有关系
public static <T> T first(List<T> list) { return list.get(0); }

// 用 ?：类型只出现一次，且不关心具体类型
public static int size(Collection<?> c) { return c.size(); }
```

## 9. 什么是无界通配符？`List<?>` 和 `List` 有区别吗？
一句话：无界通配符 `<?>` 表示“某个未知但固定的类型”，能接收任何参数化类型且保持类型安全；原生类型 `List` 则是直接关掉了泛型检查。

### 9.1 无界通配符的用途
适合实现不依赖具体类型参数的简单方法，比如只用到 size()、clear()、remove(Object)、contains(Object)、Object 的方法。需要写入时，可以用一个私有泛型方法“捕获”通配符的类型（capture helper）：
```java
public static void printAll(List<?> list) {
    for (Object o : list) {              // 读出来只能当 Object 用
        System.out.println(o);
    }
}

public static void swap(List<?> list, int i, int j) {
    // list.set(i, list.get(j));          // 编译错误：CAP#1 与 CAP#2 不兼容
    swapHelper(list, i, j);               // 交给泛型方法，编译器把 ? 捕获为 T
}

private static <T> void swapHelper(List<T> list, int i, int j) {
    list.set(i, list.set(j, list.get(i)));
}
```

对外暴露 List<?> 签名更简洁，内部用泛型方法完成写入。JDK 的 Collections.swap(List<?> list, int i, int j) 对外也是这个签名（内部用了原生类型实现）。

### 9.2 `List`、`List<Object>`、`List<?>` 三者对比
| 对比项 | List（原生类型） | List<Object> | List<?> |
| --- | --- | --- | --- |
| 含义 | 关闭泛型检查 | 元素类型就是 Object | 元素是某个未知但固定的类型 |
| 能否接收 `List<String>` 赋值 | 能 | 不能（泛型不变） | 能 |
| `add("x")` | 能，但有 unchecked 警告 | 能 | 编译错误，只能 `add(null)` |
| `get()` 返回 | Object | Object | Object |
| 类型安全 | 否，错误可能推迟到运行期 | 是 | 是 |
| 典型用途 | 兼容 JDK 5 之前的代码；`List.class`、`instanceof List` 只能用原生形式 | 确实要混放任意对象 | 只读，或只做与元素类型无关的操作 |

```java
List<?> list = new ArrayList<String>();
// list.add("sss");   // 编译错误：编译器不知道 ? 到底是不是 String
list.add(null);        // 唯一允许的写入：null 属于任何引用类型
list.clear();          // 与元素类型无关的方法可以调用

List list2 = new ArrayList<Integer>();
list2.add("sss");      // 只有 unchecked 警告，编译通过：一个 Integer 列表被混进了 String
```

补充：原生类型不等于 List<Object>。使用原生类型时，连它的成员方法的泛型信息也会被全部擦掉，例如原生 Class 的 getAnnotation() 返回的是 Annotation 而不是具体注解类型。


## 10. 什么是上边界通配符和下边界通配符？
一句话：`? extends X` 表示 X 或其子类型，适合读（生产者）；`? super X` 表示 X 或其父类型，适合写（消费者）。口诀 PECS：Producer Extends, Consumer Super。

### 10.1 读写能力对比
| 写法 | 能接收的实参 | `get()` 读出的类型 | `add()` 能写入 | 原因 |
| --- | --- | --- | --- | --- |
| `List<? extends Number>` | `List<Number>`、`List<Integer>`、`List<Double>` | Number | 只能 null | 不知道具体是 Integer 还是 Double，写任何具体类型都可能污染列表；但不管是哪种，元素一定是 Number |
| `List<? super Integer>` | `List<Integer>`、`List<Number>`、`List<Object>` | Object | Integer（及其子类型） | 列表至少能装 Integer，所以写 Integer 一定安全；但不知道具体是哪一层父类，读出只能当 Object |

```java
List<? extends Number> producer = List.of(1, 2, 3);
Number n = producer.get(0);     // OK
// producer.add(4);             // 编译错误

List<? super Integer> consumer = new ArrayList<Number>();
consumer.add(4);                // OK
Object o = consumer.get(0);     // 只能当 Object 读
// Integer i = consumer.get(0); // 编译错误
```

### 10.2 PECS 的典型例子
```java
// java.util.Collections
public static <T> void copy(List<? super T> dest, List<? extends T> src)
//                          dest 消费元素（写）→ super    src 生产元素（读）→ extends

List<Integer> ints = List.of(1, 2);
List<Number> nums = new ArrayList<>(Arrays.asList(0.0, 0.0));
Collections.copy(nums, ints);   // T = Integer：从 List<Integer> 读，往 List<Number> 写
```

- `List.sort(Comparator<? super E> c)`：Comparator 是消费者，所以可以用 `Comparator<Number>` 给 `List<Integer>` 排序。
- `Collection.addAll(Collection<? extends E> c)`：参数是生产者，所以 `List<Number>` 可以 `addAll` 一个 `List<Integer>`。
- Comparable 和 Comparator 永远是消费者，所以推荐写 `Comparable<? super T>`、`Comparator<? super T>`。

### 10.3 多重边界（只属于类型参数 T）
```java
<T extends Number & Comparable<T> & Serializable>   // 合法：类必须放在第一个，至多一个类，接口不限
// <T extends Comparable<T> & Number>               // 非法：类不在第一位
// List<? extends Number & Serializable>            // 非法：通配符只能有一个边界
```

注意：多重边界只能用于类型参数声明，通配符只能有一个边界；擦除时取第一个边界。

一个精妙的 JDK 例子：

```java
public static <T extends Object & Comparable<? super T>> T max(Collection<? extends T> coll)
```

这里故意把 Object 写在第一位，让 T 擦除为 Object，使方法的字节码签名保持与 JDK 5 之前的 Object max(Collection) 一致，保证二进制兼容；若写成 <T extends Comparable<? super T>>，擦除后返回值会变成 Comparable。

### 10.4 `T extends xxx` 与 `? extends xxx` 的区别
| 对比项 | T extends xxx | ? extends xxx |
| --- | --- | --- |
| 是什么 | 声明一个带上界的类型参数 | 参数化类型中的一个通配符实参 |
| 写在哪里 | 类、接口、方法的 `<>` 声明处 | 字段、局部变量、方法参数、返回类型的类型实参处 |
| 能否在别处引用 | 能，可用 T 声明变量、关联多个参数 | 不能 |
| 多重边界 | 支持 `&` | 不支持 |
| 写入 | `List<T>` 可以写 T | `List<? extends X>` 只能写 null |
| 擦除 | 擦除为 xxx | 所在的参数化类型擦除为原生类型 |

### 10.5 `Class<?>` 和 `Class` 的区别
- `Class` 是泛型类 `Class<T>` 的原生类型；开启 `-Xlint:rawtypes` 或在 IDE 中会得到 rawtypes 警告（默认 javac 编译不会报这个警告）。
- `Class<?>` 明确表示“某个类的 Class 对象，类型未知”，保留类型检查，是推荐写法。
- 知道具体类型时用 `Class<T>`，可以得到类型安全的结果：`clazz.cast(obj)` 返回 T，`clazz.getDeclaredConstructor().newInstance()` 返回 T。
- `obj.getClass()` 的返回类型是 `Class<? extends |X|>`（|X| 为 obj 静态类型的擦除），如 `String s; s.getClass()` 得到 `Class<? extends String>`。
- 更新：`Class.newInstance()` 自 JDK 9 起被标记为 `@Deprecated`（它会绕过编译期受检异常检查），应改用 `getDeclaredConstructor().newInstance()`。


## 11. 编译判断题（通配符）
公共定义：

```java
class Shape { /* ... */ }
class Circle extends Shape { /* ... */ }
class Rectangle extends Shape { /* ... */ }
class Node<T> { /* ... */ }
```

### 11.1 题 1：`Node<Circle>` 能赋给 `Node<Shape>` 吗？
```java
Node<Circle> nc = new Node<>();
Node<Shape>  ns = nc;      // ← 这一行
```

结论：不能编译。泛型是不变的：尽管 Circle 是 Shape 的子类，`Node<Circle>` 与 `Node<Shape>` 之间没有子类型关系。否则可以通过 `ns` 往里放入 Rectangle，破坏 `nc` 的类型安全。

改法：

```java
Node<? extends Shape> ns = nc;   // OK：用上边界通配符获得协变
```

### 11.2 题 2：`ChildNode<Circle>` 能赋给 `Node<Circle>` 吗？
```java
class ChildNode<T> extends Node<T> { }

ChildNode<Circle> nc = new ChildNode<>();
Node<Circle>      ns = nc;
```

结论：可以编译。类型实参相同（都是 Circle）时，泛型类之间按原始的继承关系构成子类型：`ChildNode<Circle>` 是 `Node<Circle>` 的子类型。同理 `ArrayList<String>` 是 `List<String>` 的子类型。

规律对照：

| 赋值 | 能否编译 | 原因 |
| --- | --- | --- |
| `Node<Shape> = Node<Circle>` | 否 | 类型实参不同，泛型不变 |
| `Node<Circle> = ChildNode<Circle>` | 是 | 实参相同，沿类的继承链 |
| `Node<? extends Shape> = ChildNode<Circle>` | 是 | 继承链 + 通配符协变 |
| `Node<Shape> = ChildNode<Circle>` | 否 | 实参仍然不同 |

### 11.3 题 3：下面的方法能否编译？
```java
public static void print(List<? extends Number> list) {
    for (Number n : list)
        System.out.print(n + " ");
    System.out.println();
}
```

结论：可以编译。`List<? extends Number>` 中的元素一定是 Number 或其子类，所以能安全地以 Number 读出；该方法只读不写，符合 PECS 中的“生产者用 extends”。

延伸：

```java
print(List.of(1, 2, 3));        // OK：List<Integer>
print(List.of(1.5, 2.5));       // OK：List<Double>

public static void bad(List<? extends Number> list) {
    // list.add(1);              // 编译错误：实际可能是 List<Double>
    list.add(null);              // 唯一允许的写入
}
```