# 07 Java 反射机制详解

## 1. 何为反射？
一句话：反射是程序在运行时以 Class 对象为入口，获取类的结构信息（字段、方法、构造器、注解、泛型签名等），并在访问规则允许时动态创建对象、调用方法、读写字段的能力。

详细解释：
- 普通调用（`obj.method()`）的调用目标在编译期就确定了；反射把“找成员、调成员”推迟到运行期，用“名字字符串 + 参数类型”来定位成员。框架因此能在不知道业务类的情况下操作业务类，所以反射被称为框架的灵魂。
- 类加载后，JVM 在元空间保存类的元数据，并在堆中创建一个对应的 `java.lang.Class` 对象，它就是反射的入口。同一个类加载器加载的同一个类，只有一个 Class 对象。
- 核心 API 位于 `java.lang.Class` 和 `java.lang.reflect` 包：

| 类 | 作用 |
| --- | --- |
| `Class<T>` | 类的运行时表示，获取其他反射对象的入口 |
| `Field` | 字段：`get` / `set` 读写字段值，`getGenericType` 获取泛型类型 |
| `Method` | 方法：`invoke(obj, args...)` 调用方法 |
| `Constructor<T>` | 构造器：`newInstance(args...)` 创建对象 |
| `Modifier` | 解析 `public`、`static`、`final` 等修饰符 |
| `Array` | 动态创建、读写数组 |
| `Proxy` / `InvocationHandler` | JDK 动态代理 |

### 1.1 getXxx 与 getDeclaredXxx 的区别
一句话：getXxx 查的是 public 成员（含继承来的），getDeclaredXxx 查的是当前类自己声明的全部成员（不含继承）。

| API | 访问修饰符范围 | 是否包含继承的成员 |
| --- | --- | --- |
| `getMethods()` | 仅 public | 包含父类、父接口的 public 方法（接口的 static 方法除外） |
| `getDeclaredMethods()` | public / protected / 默认 / private | 不包含；也不包含构造器 |
| `getFields()` | 仅 public | 包含父类、父接口的 public 字段 |
| `getDeclaredFields()` | 全部 | 不包含 |
| `getConstructors()` | 仅 public | 构造器不能继承，只有当前类的 |
| `getDeclaredConstructors()` | 全部 | 只有当前类的 |

补充要点：
- 单个成员同理：`getMethod(name, paramTypes...)` 只找 public（含继承），`getDeclaredMethod(name, paramTypes...)` 只找当前类声明的。要拿父类的 private 成员，需要沿 `getSuperclass()` 逐级调用 `getDeclaredXxx`。
- `getDeclaredMethods()` 返回的数组没有固定顺序，并且可能包含编译器生成的合成方法，例如桥方法和 lambda 对应的 `lambda$main$0`，可用 `method.isSynthetic()` 过滤。
- 查找方法时必须给出精确的参数类型：`getMethod("foo", int.class)` 和 `getMethod("foo", Integer.class)` 找的是两个不同的方法。

### 1.2 访问边界
能“看到”成员不等于能“调用”成员，反射调用受三层限制：

1.  Java 语言访问检查：private 等成员默认不能通过反射访问，调用 setAccessible(true) 可以关闭这项检查。
2.  模块系统（JDK 9+）：如果目标类所在模块没有对调用方 opens 该包，setAccessible(true) 会抛出 InaccessibleObjectException。JDK 16 起对 JDK 内部默认强封装，JDK 17 起 --illegal-access 参数不再生效，只能用 --add-opens 显式开放。
3.  final 字段：JDK 26 起（JEP 500），通过深度反射修改 final 实例字段时，默认会在运行时打印警告，后续版本将改为直接抛异常；需要时用 --enable-final-field-mutation 按模块放行。static final 字段和 record 字段即使 setAccessible(true) 也不能修改。

另外，SecurityManager 已在 JDK 17 废弃，并在 JDK 24 被永久禁用，现在不能再依靠它来限制反射。

## 2. 反射的应用场景
一句话：业务代码很少直接写反射，但 Spring、MyBatis、Jackson、JUnit 等框架靠反射实现“按约定自动创建、装配、映射、调用”，动态代理和注解处理也都建立在反射之上。

| 场景 | 反射做了什么 |
| --- | --- |
| Spring IoC | 通过构造器反射实例化 Bean，通过字段 / setter 反射注入依赖，反射调用 `@PostConstruct` 等生命周期方法 |
| Spring AOP | 用 JDK 动态代理或 CGLIB 生成代理对象，在目标方法前后织入增强逻辑 |
| MyBatis | Mapper 接口由 JDK 动态代理（MapperProxy）生成实现；结果集映射时通过 Reflector / MetaObject 反射调用 setter 或写字段 |
| Jackson / Gson | 反射读取字段或 getter 生成 JSON，反序列化时反射创建对象并赋值 |
| JUnit | 反射查找带 `@Test` 的方法并调用 |
| SPI（ServiceLoader） | 读取 `META-INF/services` 中的类名，反射创建实现类实例 |

### 2.1 动态代理
一句话：JDK 动态代理在运行时生成一个实现了指定接口的代理类，代理对象的每次方法调用都会转发到 InvocationHandler.invoke()，再由 Method.invoke() 反射调用真实对象。

```java
public interface SmsService {
    String send(String message);
}
```

```java
public class SmsServiceImpl implements SmsService {
    @Override
    public String send(String message) {
        System.out.println("send message: " + message);
        return message;
    }
}
```

```java
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public class DebugInvocationHandler implements InvocationHandler {
    /**
     * 代理类中的真实对象
     */
    private final Object target;

    public DebugInvocationHandler(Object target) {
        this.target = target;
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        System.out.println("before method " + method.getName());
        try {
            // 反射调用真实对象的方法
            Object result = method.invoke(target, args);
            System.out.println("after method " + method.getName());
            return result;
        } catch (InvocationTargetException e) {
            // 目标方法抛出的异常被包装在 InvocationTargetException 中，取出原始异常再抛出
            throw e.getCause();
        }
    }
}
```

```java
import java.lang.reflect.Proxy;

public class Main {
    public static void main(String[] args) {
        SmsService target = new SmsServiceImpl();
        SmsService proxy = (SmsService) Proxy.newProxyInstance(
                target.getClass().getClassLoader(),   // 类加载器
                target.getClass().getInterfaces(),    // 代理类要实现的接口
                new DebugInvocationHandler(target));  // 调用处理器
        proxy.send("java");
    }
}
```

输出：

```text
before method send
send message: java
after method send
```

要点：
- 为什么要捕获 InvocationTargetException：目标方法抛出的异常会被 Method.invoke() 包装成 InvocationTargetException。如果直接抛出这个受检异常，而接口方法没有声明它，调用方会收到 UndeclaredThrowableException。所以要用 e.getCause() 还原原始异常。
- JDK 动态代理只能代理接口。没有接口的类要用 CGLIB：它通过 ASM 生成目标类的子类，所以 final 类和 final 方法无法被代理。
- Spring AOP 的选择规则：目标类实现了接口时默认用 JDK 代理，否则用 CGLIB；Spring Boot 2.0 起 spring.aop.proxy-target-class 默认为 true，即默认使用 CGLIB。

### 2.2 注解
一句话：注解本身只是元数据，不会自己执行；框架在运行时通过反射读取类、字段、方法、参数上的注解，再根据注解做相应处理。只有 @Retention(RetentionPolicy.RUNTIME) 的注解才能被反射读到。

以 Spring 为例：
- `@Component`：组件扫描阶段，Spring 用 ASM 直接读取 .class 文件中的注解元数据来筛选候选类，这一步不加载类；确定是 Bean 后，再通过反射调用构造器创建实例。
- `@Value`：AutowiredAnnotationBeanPostProcessor 通过反射找到带 `@Value` 的字段或方法，从 Environment 解析 `${...}` 占位符并做类型转换，最后用 `field.set()` 或 `method.invoke()` 注入值。

下面用一个自定义注解模拟 @Value 的注入过程：

```java
import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME)   // 必须是 RUNTIME，否则运行时反射读不到
@Target(ElementType.FIELD)
public @interface MyValue {
    String value();                    // 配置项的 key
}
```

```java
public class AppConfig {
    @MyValue("app.name")
    private String appName;

    public String getAppName() {
        return appName;
    }
}
```

```java
import java.lang.reflect.Field;
import java.util.Properties;

public class ValueInjector {
    public static void inject(Object bean, Properties props) throws IllegalAccessException {
        for (Field field : bean.getClass().getDeclaredFields()) {
            MyValue anno = field.getAnnotation(MyValue.class);  // 反射读取注解
            if (anno != null) {
                field.setAccessible(true);
                field.set(bean, props.getProperty(anno.value())); // 反射写入字段
            }
        }
    }

    public static void main(String[] args) throws IllegalAccessException {
        Properties props = new Properties();
        props.setProperty("app.name", "JavaGuide");
        AppConfig config = new AppConfig();
        inject(config, props);
        System.out.println(config.getAppName()); // JavaGuide
    }
}
```

补充：运行时拿到的注解对象，本身也是 JDK 动态代理生成的实例，调用 anno.value() 实际上是由 AnnotationInvocationHandler 返回对应的属性值。

## 3. 反射机制的优缺点
一句话：反射用编译期的类型安全和一部分性能，换来了运行期的灵活性；框架适合用反射，业务热点代码应尽量避免。

| 方面 | 内容 |
| --- | --- |
| 优点 | 代码更灵活、解耦：类名、方法名可以来自配置或注解，不必在编译期写死；能写出对任意类型都适用的通用代码（IoC、ORM、序列化、测试框架），为框架“开箱即用”提供了基础 |
| 缺点 | 破坏封装、绕过泛型检查等安全问题；性能比直接调用差；失去编译期检查，可读性和可维护性下降；受模块系统和 GraalVM Native Image 限制 |

### 3.1 安全问题（破坏封装、绕过泛型检查）
- 可以通过 `setAccessible(true)` 访问和修改 private 成员，破坏类的封装与不变式。
- 可以无视泛型的类型检查：泛型检查只发生在编译期，编译后类型参数被擦除，运行时 `List<Integer>` 的 add 方法签名其实是 `add(Object)`。

```java
List<Integer> list = new ArrayList<>();
list.add(1);
// list.add("a");  // 编译错误

Method add = list.getClass().getMethod("add", Object.class);
add.invoke(list, "a");                 // 编译期检查被绕过，运行时也不报错
System.out.println(list);              // [1, a]
Integer x = list.get(1);               // 运行时抛 ClassCastException
```

这类问题不会在写入时暴露，而是在之后取值时才抛异常，排查成本高。

### 3.2 性能较差
反射调用比直接调用慢，主要原因有：

1.  成员查找开销：getDeclaredMethod 等需要按名字和参数类型匹配，并且每次都会返回一个新的 Method 副本。
2.  装箱与数组：参数要装进 Object[]，基本类型参数和返回值要装箱 / 拆箱。
3.  访问检查：未调用 setAccessible(true) 时，每次调用都要做访问权限检查。
4.  难以优化：调用目标在运行时才确定，JIT 难以像直接调用那样做内联。
5.  异常包装：目标方法的异常会被包装成 InvocationTargetException。

实现的演进：
- JDK 8 及以前：Method.invoke 前 15 次走 native 实现（NativeMethodAccessorImpl），超过阈值后动态生成字节码访问器 GeneratedMethodAccessor，这个机制叫 inflation。
- JDK 18 起（JEP 416）：Method、Constructor、Field 的核心反射改用 MethodHandle 重新实现。当 Method 对象保存在 static final 字段中时，JIT 可以把它当作常量来优化。

常见优化手段：
- 缓存反射对象：Method / Field / Constructor 只查找一次，之后复用。Spring 的 ReflectionUtils、MyBatis 的 Reflector 都做了缓存。
- 对已缓存的对象调用 setAccessible(true)，跳过每次的访问检查。
- 热点路径改用 MethodHandle / VarHandle，或用 LambdaMetafactory 生成函数式接口实现，接近直接调用的性能。

对框架来说，反射主要集中在启动阶段（扫描、创建 Bean），运行期又有缓存，所以实际影响不大。

### 3.3 失去编译期检查
方法名、字段名都是字符串，写错或重构改名后编译器不会报错，只能在运行时抛 NoSuchMethodException / NoSuchFieldException。IDE 的“查找引用”“重命名”也追踪不到这些调用，代码更难读、更难维护。

### 3.4 受新平台特性限制
- 模块系统：跨模块深度反射需要目标模块 opens 对应包，否则 setAccessible(true) 失败。
- GraalVM Native Image：采用封闭世界假设，构建期必须知道哪些类和成员会被反射访问，需要提供反射配置（reflect-config.json，或 Spring Boot 3 AOT 生成的 RuntimeHints），否则运行时找不到这些成员。

## 4. 获取 Class 对象的四种方式
一句话：反射的入口是 Class 对象，它把类的方法、字段等信息提供给运行中的程序。获取方式有四种，区别在于编译期是否需要知道类型以及是否触发类初始化（执行静态代码块、给静态变量赋值）。

| 方式 | 编译期需要知道类型 | 是否触发初始化 | 典型场景 |
| --- | --- | --- | --- |
| 类名 `.class` | 是 | 否 | 类型已知；作为 `Class<T>` 参数传递 |
| `Class.forName("全限定类名")` | 否 | 是（默认） | 类名来自配置；早期手动加载 JDBC 驱动 |
| 对象 `.getClass()` | 需要有实例 | 已有实例，类必然已初始化 | 获取对象的运行时类型 |
| `ClassLoader.loadClass("全限定类名")` | 否 | 否（只加载，不链接、不初始化） | 自定义类加载器、热部署、延迟加载 |

### 4.1 类名.class
```java
Class<TargetObject> clazz = TargetObject.class;
```

适用于编译时已经知道具体类型的场景。获取类字面量会让类被加载，但不会触发初始化。基本类型和数组也有类字面量：int.class、String[].class；int.class 与 Integer.TYPE 相同，但与 Integer.class 不同。

### 4.2 Class.forName()
```java
Class<?> clazz1 = Class.forName("cn.javaguide.TargetObject");
```

- 参数必须是全限定类名，内部类用 `$` 连接，如 `cn.javaguide.Outer$Inner`。
- 单参数版本使用调用方的类加载器，并且会初始化类。
- 用三参数版本可以控制是否初始化：`Class.forName(name, false, classLoader)`。
- JDBC 4.0 起，DriverManager 通过 SPI 自动加载驱动，不必再手写 `Class.forName("com.mysql.cj.jdbc.Driver")`。

### 4.3 对象.getClass()
```java
TargetObject o = new TargetObject();
Class<? extends TargetObject> clazz2 = o.getClass();
```

返回的是对象的运行时类型，而不是变量的声明类型：Object s = "abc"; s.getClass() 得到的是 String.class。

### 4.4 ClassLoader.loadClass()
```java
Class<?> clazz3 = ClassLoader.getSystemClassLoader().loadClass("cn.javaguide.TargetObject");
```

通过类加载器获取 Class 对象只完成加载，不会进行链接和初始化，所以静态代码块不会执行，静态变量也不会被赋值。

### 4.5 验证初始化时机
```java
package cn.javaguide;

class Init {
    static {
        System.out.println("Init 静态代码块执行");
    }
}

public class InitDemo {
    public static void main(String[] args) throws ClassNotFoundException {
        ClassLoader loader = InitDemo.class.getClassLoader();

        Class<?> c1 = Init.class;                                      // 无输出
        Class<?> c2 = loader.loadClass("cn.javaguide.Init");          // 无输出
        Class<?> c3 = Class.forName("cn.javaguide.Init", false, loader); // 无输出
        Class<?> c4 = Class.forName("cn.javaguide.Init");             // 输出：Init 静态代码块执行

        System.out.println(c1 == c2 && c2 == c3 && c3 == c4);         // true
    }
}
```

输出：

```text
Init 静态代码块执行
true
```

结论：同一个类加载器下，不同方式拿到的是同一个 Class 对象；一个类只会初始化一次，所以静态代码块只执行一次。

## 5. 反射的基本操作
一句话：拿到 Class 对象后，用 getDeclaredConstructor().newInstance() 创建对象，用 getDeclaredMethod + invoke 调用方法，用 getDeclaredField + get/set 读写字段；访问 private 成员前要先 setAccessible(true)。

流程：获取 Class → 创建实例 → 获取 Method / Field / Constructor → 必要时 setAccessible(true) → invoke / get / set。

### 5.1 被操作的类 TargetObject
```java
package cn.javaguide;

public class TargetObject {
    private String value;

    public TargetObject() {
        value = "JavaGuide";
    }

    public void publicMethod(String s) {
        System.out.println("I love " + s);
    }

    private void privateMethod() {
        System.out.println("value is " + value);
    }
}
```

### 5.2 使用反射操作这个类的方法和字段
```java
package cn.javaguide;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class Main {
    // ClassNotFoundException、NoSuchMethodException、NoSuchFieldException、
    // IllegalAccessException、InstantiationException、InvocationTargetException
    // 都是 ReflectiveOperationException 的子类（JDK 7+）
    public static void main(String[] args) throws ReflectiveOperationException {
        /*
         * 获取 TargetObject 类的 Class 对象并创建实例
         * Class.newInstance() 从 JDK 9 起已废弃，应通过构造器创建
         */
        Class<?> targetClass = Class.forName("cn.javaguide.TargetObject");
        TargetObject targetObject = (TargetObject) targetClass.getDeclaredConstructor().newInstance();

        /*
         * 获取 TargetObject 类中声明的所有方法（不含继承的方法，返回顺序不固定）
         */
        Method[] methods = targetClass.getDeclaredMethods();
        for (Method method : methods) {
            System.out.println(method.getName());
        }

        /*
         * 获取指定的 public 方法并调用（需要给出精确的参数类型）
         */
        Method publicMethod = targetClass.getDeclaredMethod("publicMethod", String.class);
        publicMethod.invoke(targetObject, "JavaGuide");

        /*
         * 获取 private 字段并修改它的值
         */
        Field field = targetClass.getDeclaredField("value");
        // value 是 private 字段，需要关闭 Java 语言访问检查
        field.setAccessible(true);
        System.out.println("before: " + field.get(targetObject));
        field.set(targetObject, "Reflection");

        /*
         * 调用 private 方法
         */
        Method privateMethod = targetClass.getDeclaredMethod("privateMethod");
        // privateMethod 是 private 方法，需要关闭 Java 语言访问检查
        privateMethod.setAccessible(true);
        privateMethod.invoke(targetObject);
    }
}
```

输出：

```text
publicMethod
privateMethod
I love JavaGuide
before: JavaGuide
value is Reflection
```

说明：
- 前两行来自 getDeclaredMethods()，它的返回顺序没有保证，两行的先后可能不同。
- 字段被改成了与构造器默认值不同的 Reflection，所以最后一行能证明修改确实生效。
- setAccessible(true) 关闭的是 Java 语言层面的访问检查，并不是关闭所有安全机制。本例中 Main 与 TargetObject 位于同一个模块（类路径上的未命名模块），所以可以成功；跨模块访问未 opens 的包会抛 InaccessibleObjectException。
- 如果运行时抛 ClassNotFoundException，原因通常是 Class.forName() 中的全限定类名与 TargetObject 实际所在的包不一致，需要把 cn.javaguide 改成自己的包名：

```java
Class<?> targetClass = Class.forName("cn.javaguide.TargetObject");
```

### 5.3 其他常用操作
```java
import java.lang.reflect.*;
import java.util.List;

public class MoreDemo {
    private List<String> names;

    public static int add(int a, int b) {
        return a + b;
    }

    public static void fail() {
        throw new IllegalStateException("boom");
    }

    public static void main(String[] args) throws Exception {
        Class<MoreDemo> clazz = MoreDemo.class;

        // 1. 调用 static 方法：第一个参数传 null
        Method add = clazz.getMethod("add", int.class, int.class);
        System.out.println(add.invoke(null, 1, 2));                    // 3（返回值被装箱成 Integer）

        // 2. 调用有参构造器
        Constructor<StringBuilder> ctor = StringBuilder.class.getConstructor(String.class);
        StringBuilder sb = ctor.newInstance("abc");
        System.out.println(sb);                                        // abc

        // 3. 读取字段的泛型信息（擦除后仍保留在字段签名中）
        Field names = clazz.getDeclaredField("names");
        ParameterizedType type = (ParameterizedType) names.getGenericType();
        System.out.println(type.getActualTypeArguments()[0]);          // class java.lang.String

        // 4. 判断修饰符
        System.out.println(Modifier.isStatic(add.getModifiers()));     // true

        // 5. 动态创建数组
        int[] arr = (int[]) Array.newInstance(int.class, 3);
        Array.set(arr, 0, 10);
        System.out.println(arr[0]);                                    // 10

        // 6. 目标方法抛出的异常被包装在 InvocationTargetException 中
        try {
            clazz.getMethod("fail").invoke(null);
        } catch (InvocationTargetException e) {
            System.out.println(e.getCause());     // java.lang.IllegalStateException: boom
        }
    }
}
```

| 要点 | 说明 |
| --- | --- |
| 调用 static 方法 | invoke 的第一个参数传 null |
| 基本类型参数 | 查找时用 int.class，调用时自动装箱、拆箱 |
| 泛型信息 | 对象上的类型参数在运行时被擦除，但字段、方法签名、父类声明中的泛型可以通过 getGenericType()、getGenericReturnType()、getGenericSuperclass() 读到 |
| 异常 | 目标方法的异常统一包装为 InvocationTargetException，用 getCause() 取原始异常 |

