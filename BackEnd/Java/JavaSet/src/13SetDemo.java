package BackEnd.Java.JavaSet.src;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.stream.Collectors;

/**
 * 集合运算和各种 Set 实现的示例，对应第 13 篇文档。
 * 包含 HashSet、LinkedHashSet、TreeSet、EnumSet、不可变集合以及线程安全的 Set 示例。
 */
class SetDemo {

    public static void main(String[] args) {
        demonstrateSetOperations();
        demonstrateHashSet();
        demonstrateLinkedHashSet();
        demonstrateTreeSet();
        demonstrateOtherSets();
        demonstrateConcurrentSets();
        demonstrateIteratorRemoval();
        demonstrateConversions();
    }

    // 演示 Set 的基本操作，包括并集、交集和差集
    private static void demonstrateSetOperations() {
        System.out.println("=== Set 集合运算 ===");
        Set<Integer> a = new HashSet<>(Arrays.asList(1, 2, 3, 4));
        Set<Integer> b = new HashSet<>(Arrays.asList(3, 4, 5, 6));

        Set<Integer> union = new HashSet<>(a);
        union.addAll(b);
        Set<Integer> intersection = new HashSet<>(a);
        intersection.retainAll(b);
        Set<Integer> difference = new HashSet<>(a);
        difference.removeAll(b);

        System.out.println("并集：" + union);
        System.out.println("交集：" + intersection);
        System.out.println("差集：" + difference);
        System.out.println("a 包含交集：" + a.containsAll(intersection));
    }

    // 演示 HashSet 的去重特性
    private static void demonstrateHashSet() {
        System.out.println("\n=== HashSet 去重 ===");
        Set<String> names = new HashSet<>();
        System.out.println("首次添加 Java：" + names.add("Java"));
        System.out.println("重复添加 Java：" + names.add("Java"));
        names.addAll(Arrays.asList("banana", "apple", "cherry"));
        System.out.println("遍历顺序不保证：" + names);

        // 演示自定义对象在 HashSet 中的去重
        Set<User> users = new HashSet<>();
        users.add(new User("Tom"));
        users.add(new User("Tom"));
        users.add(new User("Jerry")); // 添加不同的用户实例    可以测试 HashSet 的去重效果
        users.add(new User("Alice")); // 添加不同的用户实例
        users.add(new User("Bob")); // 添加不同的用户实例
        System.out.println("equals 和 hashCode 一致后的数量：" + users.size());
    }

    // 演示 LinkedHashSet 保持插入顺序
    private static void demonstrateLinkedHashSet() {
        System.out.println("\n=== LinkedHashSet 保持插入顺序 ===");
        Set<String> values = new LinkedHashSet<>();
        values.add("c");
        values.add("a");
        values.add("b");
        values.add("a");
        System.out.println("重复添加不改变顺序：" + values);

        // 演示 List 去重并保持原顺序
        List<Integer> list = Arrays.asList(3, 1, 3, 2, 1);
        List<Integer> distinct = new ArrayList<>(new LinkedHashSet<>(list));
        System.out.println("List 按原顺序去重：" + distinct);
    }

    // 演示 TreeSet 的排序与导航特性
    private static void demonstrateTreeSet() {
        System.out.println("\n=== TreeSet 排序与导航 ===");
        Set<Student> naturalOrder = new TreeSet<>();
        naturalOrder.add(new Student("Alice", 20));
        naturalOrder.add(new Student("Bob", 20));
        System.out.println("只按年龄比较，同龄学生视为重复：" + naturalOrder);

        Set<Student> customOrder = new TreeSet<>(
                Comparator.comparingInt((Student student) -> student.age)
                        .thenComparing(student -> student.name));
        customOrder.add(new Student("Alice", 20));
        customOrder.add(new Student("Bob", 20));
        System.out.println("先按年龄、再按姓名排序：" + customOrder);

        TreeSet<Integer> numbers =
                new TreeSet<>(Arrays.asList(10, 20, 30, 40, 50));
        System.out.println("first / last：" + numbers.first() + " / " + numbers.last());
        System.out.println("lower / floor(30)：" + numbers.lower(30) + " / " + numbers.floor(30));
        System.out.println("higher(30) / ceiling(35)："
                + numbers.higher(30) + " / " + numbers.ceiling(35));
        System.out.println("headSet(30)：" + numbers.headSet(30));
        System.out.println("tailSet(30)：" + numbers.tailSet(30));
        System.out.println("subSet(20, 40)：" + numbers.subSet(20, 40));
        System.out.println("descendingSet：" + numbers.descendingSet());
        System.out.println("pollFirst：" + numbers.pollFirst() + "，剩余：" + numbers);

        Set<String> nullable = new TreeSet<>(
                Comparator.nullsFirst(Comparator.naturalOrder()));
        nullable.add(null);
        nullable.add("Java");
        System.out.println("支持 null 的比较器：" + nullable);
    }

    // 演示 EnumSet 和不可变集合
    private static void demonstrateOtherSets() {
        System.out.println("\n=== EnumSet 和不可变集合 ===");
        EnumSet<DayOfWeek> weekend =
                EnumSet.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);
        EnumSet<DayOfWeek> workdays = EnumSet.complementOf(weekend);
        System.out.println("周末：" + weekend);
        System.out.println("工作日：" + workdays);

        Set<String> immutable = Set.of("a", "b", "c");
        System.out.println("Set.of：" + immutable);
        try {
            immutable.add("d");
        } catch (UnsupportedOperationException e) {
            System.out.println("Set.of 不支持修改：" + e);
        }

        Set<String> backing = new LinkedHashSet<>();
        Set<String> view = Collections.unmodifiableSet(backing);
        backing.add("Java");
        System.out.println("只读视图反映原集合修改：" + view);
        System.out.println("空集合：" + Collections.emptySet());
        System.out.println("单元素集合：" + Collections.singleton("Java"));
    }

    // 演示线程安全的 Set
    private static void demonstrateConcurrentSets() {
        System.out.println("\n=== 线程安全的 Set ===");
        Set<String> concurrent = ConcurrentHashMap.newKeySet();
        concurrent.add("Java");
        System.out.println("ConcurrentHashMap.newKeySet：" + concurrent);

        Set<String> synchronizedSet = Collections.synchronizedSet(new HashSet<>());
        synchronizedSet.add("Java");
        synchronized (synchronizedSet) {
            for (String value : synchronizedSet) {
                System.out.println("同步遍历：" + value);
            }
        }

        Set<String> copyOnWrite = new CopyOnWriteArraySet<>();
        copyOnWrite.add("first");
        Iterator<String> snapshot = copyOnWrite.iterator();
        copyOnWrite.add("second");
        System.out.println("写时复制迭代器的快照：" + snapshot.next());
        System.out.println("快照还有下一个元素：" + snapshot.hasNext());

        Set<Integer> sortedConcurrent =
                new ConcurrentSkipListSet<>(Arrays.asList(3, 1, 2));
        System.out.println("ConcurrentSkipListSet：" + sortedConcurrent);
    }

    // 演示迭代器的 fail-fast 行为与安全删除
    private static void demonstrateIteratorRemoval() {
        System.out.println("\n=== fail-fast 与安全删除 ===");
        Set<Integer> values = new LinkedHashSet<>(Arrays.asList(1, 2, 3, 4));
        Iterator<Integer> iterator = values.iterator();
        Integer first = iterator.next();
        values.remove(first);
        try {
            iterator.next();
        } catch (ConcurrentModificationException e) {
            System.out.println("迭代期间直接修改集合：" + e);
        }

        values = new LinkedHashSet<>(Arrays.asList(1, 2, 3, 4));
        iterator = values.iterator();
        while (iterator.hasNext()) {
            if (iterator.next() == 2) {
                iterator.remove();
            }
        }
        System.out.println("Iterator.remove 后：" + values);

        values = new LinkedHashSet<>(Arrays.asList(1, 2, 3, 4));
        values.removeIf(value -> value == 2);
        System.out.println("removeIf 后：" + values);
    }

    // 演示集合与数组的相互转换以及 List 去重   
    private static void demonstrateConversions() {
        System.out.println("\n=== List 去重及集合与数组转换 ===");
        List<Integer> list = Arrays.asList(3, 1, 3, 2, 1);
        System.out.println("HashSet 去重：" + new ArrayList<>(new HashSet<>(list)));
        System.out.println("LinkedHashSet 去重："
                + new ArrayList<>(new LinkedHashSet<>(list)));
        System.out.println("Stream 去重："
                + list.stream().distinct().collect(Collectors.toList()));

        Set<String> values = new LinkedHashSet<>(Arrays.asList("Java", "Set"));
        String[] array = values.toArray(new String[0]);
        System.out.println("集合转数组：" + Arrays.toString(array));
        System.out.println("数组转集合：" + new HashSet<>(Arrays.asList(array)));
        System.out.println("Stream 数组转集合："
                + Arrays.stream(array).collect(Collectors.toSet()));

        List<String> fixedSize = Arrays.asList(array);
        try {
            fixedSize.add("extra");
        } catch (UnsupportedOperationException e) {
            System.out.println("Arrays.asList 不支持改变长度：" + e);
        }
    }

    // 演示自定义对象在 Set 中的去重与排序
    private static final class User {
        private final String name;

        private User(String name) {
            this.name = name;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof User)) {
                return false;
            }
            User user = (User) other;
            return Objects.equals(name, user.name);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name);
        }
    }

    // 演示自定义对象在 TreeSet 中的排序
    private static final class Student implements Comparable<Student> {
        private final String name;
        private final int age;

        private Student(String name, int age) {
            this.name = name;
            this.age = age;
        }

        @Override
        public int compareTo(Student other) {
            return Integer.compare(age, other.age);
        }

        @Override
        public String toString() {
            return name + "(" + age + ")";
        }
    }
}
