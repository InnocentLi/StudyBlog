# 08 Java 代理模式详解（静态代理 / JDK 动态代理 / CGLIB）


代码示例：[静态代理与 JDK 动态代理](../src/08ProxyDemo.java)；[CGLIB 动态代理](../src/08CglibProxyDemo.java)（需添加 CGLIB 依赖）。

## 1. 代理模式
一句话总结：用代理对象代替对真实对象（real object）的访问，在不修改目标对象代码的前提下，在目标方法执行前后加入额外逻辑，从而扩展目标对象的功能。

详细解释：
- 三个角色：抽象主题（接口或父类，规定能做什么）、真实主题（目标对象，真正干活）、代理（持有目标对象引用，对外提供同样的方法，内部转调目标对象）。
- 核心作用：在目标方法执行前后插入自定义操作，例如日志、权限校验、事务、耗时统计、远程调用封装。
- 调用方无感知：调用方面向的是同一个类型（同一接口或父类），拿到的是代理还是真实对象，对调用代码没有影响。
- 与装饰器模式的区别：两者代码结构几乎一样。代理模式侧重控制访问（是否调用、何时调用、调用前后做什么），装饰器模式侧重叠加功能，且装饰器通常由调用方主动层层包装。

例子：新娘请姨妈代替自己回答新郎的提问。新郎的问题先经过姨妈过滤和处理，再到新娘。姨妈就是代理对象，被代理的行为（方法）是“接收并回复新郎的提问”。

两种实现方式：

| 实现方式 | 代理类何时产生 | 典型实现 |
| --- | --- | --- |
| 静态代理 | 编译期，手写代理类 | 自己写一个实现同一接口的代理类 |
| 动态代理 | 运行期，动态生成字节码 | JDK 动态代理、CGLIB 动态代理 |

## 2. 静态代理
一句话总结：在编译前手写一个与目标类实现同一接口的代理类，通过组合持有目标对象，在对应方法里转调目标方法并在前后加逻辑；代理关系在编译期就固定成 `.class` 文件。

详细解释：
- 实现角度：对目标对象每个方法的增强都要手动写，非常不灵活。接口一旦新增方法，目标类和代理类都要改；每个目标类都要单独写一个代理类，类的数量成倍增长。
- JVM 角度：接口、实现类、代理类在编译后都是实实在在的 `.class` 文件，运行前就已存在。
- 实际应用：业务开发中极少直接使用静态代理，它主要用来理解代理模式的结构，是学习动态代理的铺垫。

实现步骤：
1. 定义一个接口及其实现类。
2. 创建一个代理类，同样实现这个接口。
3. 将目标对象注入代理类，在代理类的对应方法中调用目标对象的对应方法。这样就通过代理类屏蔽了对目标对象的直接访问，并可在目标方法执行前后加入自己的逻辑。

代码示例：

### 2.1 定义发送短信的接口
```java
public interface SmsService {
    String send(String message);
}
```

### 2.2 实现发送短信的接口
```java
public class SmsServiceImpl implements SmsService {
    @Override
    public String send(String message) {
        System.out.println("send message:" + message);
        return message;
    }
}
```

### 2.3 创建代理类，同样实现发送短信的接口
```java
public class SmsProxy implements SmsService {

    private final SmsService smsService; // 组合：持有目标对象

    public SmsProxy(SmsService smsService) {
        this.smsService = smsService;
    }

    @Override
    public String send(String message) {
        // 调用目标方法之前，可以添加自己的操作
        System.out.println("before method send()");
        String result = smsService.send(message);
        // 调用目标方法之后，同样可以添加自己的操作
        System.out.println("after method send()");
        return result; // 把目标方法的返回值原样返回，保证调用方行为不变
    }
}
```

### 2.4 实际使用
```java
public class Main {
    public static void main(String[] args) {
        SmsService smsService = new SmsServiceImpl();
        SmsService smsProxy = new SmsProxy(smsService); // 调用方面向接口编程
        smsProxy.send("java");
    }
}
```

控制台输出：

```text
before method send()
send message:java
after method send()
```

从输出可以看出，SmsServiceImpl 的 send() 方法已被增强，而 SmsServiceImpl 本身一行没改。
要点：代理方法必须把目标方法的返回值返回出去，否则调用方拿到的结果会和直接调用目标对象不一致，代理就不再“透明”。

## 3. 动态代理
一句话总结：代理类不是手写的，而是在运行时动态生成字节码并加载进 JVM；增强逻辑统一写在一个 Handler / Interceptor 里，一份逻辑可以代理任意多个目标类。

详细解释：
- 比静态代理灵活：不需要为每个目标类单独写代理类。JDK 动态代理要求目标类实现接口；CGLIB 动态代理通过生成子类实现，目标类可以没有接口。
- JVM 角度：编译后的 `.class` 文件里没有代理类，代理类的字节码在运行时生成（JDK 内部用 ProxyGenerator，CGLIB 用 ASM），再由类加载器加载。
- 框架里几乎必用：Spring AOP（事务 `@Transactional`、切面日志等）和 RPC 框架（如 Dubbo，让调用方像调本地方法一样调远程服务）都依赖动态代理。业务代码里直接写得不多，但它是理解框架原理的基础。
- Java 中的常见实现：JDK 动态代理（JDK 自带，无需依赖）、CGLIB 动态代理（第三方库）；此外还有 Javassist、Byte Buddy 等字节码库。guide-rpc-framework 使用的是 JDK 动态代理。

### 3.1 JDK 动态代理机制

#### 3.1.1 介绍
一句话总结：核心是 `InvocationHandler` 接口和 `Proxy` 类：`Proxy.newProxyInstance()` 在运行时生成一个实现了目标接口的代理对象，代理对象上的每次方法调用都会被转发到 `InvocationHandler.invoke()`。

`Proxy.newProxyInstance()`：Proxy 类中使用频率最高的方法，用来生成代理对象。

```java
public static Object newProxyInstance(ClassLoader loader,
                                      Class<?>[] interfaces,
                                      InvocationHandler h)
    throws IllegalArgumentException
{
    ......
}
```

| 参数 | 含义 |
| --- | --- |
| `loader` | 类加载器，用于加载运行时生成的代理类，一般传目标类的类加载器 |
| `interfaces` | 代理类要实现的接口数组，一般传目标类实现的全部接口 |
| `h` | 实现了 `InvocationHandler` 接口的对象，承载自定义的增强逻辑 |

`InvocationHandler.invoke()`：要实现动态代理，还必须实现 InvocationHandler 来自定义处理逻辑。代理对象调用任何方法时，调用都会被转发到这个 invoke() 方法。

```java
public interface InvocationHandler {

    /**
     * 当你使用代理对象调用方法的时候，实际会调用到这个方法
     */
    public Object invoke(Object proxy, Method method, Object[] args)
        throws Throwable;
}
```

| 参数 | 含义 |
| --- | --- |
| `proxy` | 动态生成的代理对象实例本身（不是目标对象，也不是 Class） |
| `method` | 代理对象上被调用的那个方法，对应接口中的方法 |
| `args` | 本次调用传入的参数，无参方法时为 null |

也就是说：通过 `Proxy.newProxyInstance()` 创建的代理对象在调用方法时，实际执行的是 InvocationHandler 实现类的 invoke() 方法。你可以在 invoke() 中自定义处理逻辑，比如在目标方法执行前后做什么。

注意：在 invoke() 里不能写 `method.invoke(proxy, args)`。proxy 是代理对象，再调它的方法又会回到 invoke()，形成无限递归，最终 StackOverflowError。必须调用持有的目标对象 target。

#### 3.1.2 JDK 动态代理类使用步骤
1. 定义一个接口及其实现类。
2. 自定义 InvocationHandler 并重写 invoke 方法，在 invoke 中调用原生方法（被代理类的方法）并加入自定义处理逻辑。
3. 通过 `Proxy.newProxyInstance(ClassLoader loader, Class<?>[] interfaces, InvocationHandler h)` 创建代理对象。

#### 3.1.3 代码示例
定义发送短信的接口：

```java
public interface SmsService {
    String send(String message);
}
```

实现发送短信的接口：

```java
public class SmsServiceImpl implements SmsService {
    @Override
    public String send(String message) {
        System.out.println("send message:" + message);
        return message;
    }
}
```

定义一个 JDK 动态代理类（InvocationHandler 实现）：

```java
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public class DebugInvocationHandler implements InvocationHandler {
    /**
     * 代理类中的真实对象（目标对象）
     */
    private final Object target;

    public DebugInvocationHandler(Object target) {
        this.target = target;
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        // 调用方法之前，我们可以添加自己的操作
        System.out.println("before method " + method.getName());
        Object result;
        try {
            // 反射调用目标对象的原生方法（注意是 target，不是 proxy）
            result = method.invoke(target, args);
        } catch (InvocationTargetException e) {
            // 反射会把目标方法抛出的异常包一层，这里拆开，让调用方拿到原始异常
            throw e.getCause();
        }
        // 调用方法之后，我们同样可以添加自己的操作
        System.out.println("after method " + method.getName());
        return result;
    }
}
```

invoke() 方法：动态代理对象调用原生方法时，实际调用的是 invoke()，再由 invoke() 代替我们去调用被代理对象的原生方法。

获取代理对象的工厂类：

```java
import java.lang.reflect.Proxy;

public class JdkProxyFactory {
    public static Object getProxy(Object target) {
        return Proxy.newProxyInstance(
                target.getClass().getClassLoader(), // 目标类的类加载器
                target.getClass().getInterfaces(),  // 代理需要实现的接口，可指定多个
                new DebugInvocationHandler(target)  // 代理对象对应的自定义 InvocationHandler
        );
    }
}
```

getProxy()：通过 Proxy.newProxyInstance() 获取某个对象的代理对象。

实际使用：

```java
SmsService smsService = (SmsService) JdkProxyFactory.getProxy(new SmsServiceImpl());
smsService.send("java");
```

控制台输出：

```text
before method send
send message:java
after method send
```

注意： 返回值只能强转成接口类型 SmsService。代理类和 SmsServiceImpl 是兄弟关系（都实现 SmsService），强转成 SmsServiceImpl 会抛 ClassCastException。

#### 3.1.4 底层原理：生成的代理类长什么样
一句话总结：JDK 在运行时生成一个名为 `$Proxy0` 之类的类，它 `extends Proxy implements SmsService`，每个接口方法的实现都只是一行 `h.invoke(this, 方法对象, 参数)`。

反编译后的代理类（简化）：

```java
public final class $Proxy0 extends Proxy implements SmsService {

    private static Method m3; // 对应 SmsService.send(String)

    static {
        m3 = Class.forName("SmsService").getMethod("send", String.class);
        // 另外还有 m0/m1/m2，对应 hashCode/equals/toString
    }

    public $Proxy0(InvocationHandler h) {
        super(h); // h 保存在父类 Proxy 的字段中
    }

    @Override
    public final String send(String message) {
        try {
            return (String) super.h.invoke(this, m3, new Object[]{message});
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            // 接口没声明的受检异常，会被包装成 UndeclaredThrowableException
            throw new UndeclaredThrowableException(t);
        }
    }
}
```

从这段代码能推出的面试要点：
- 为什么 JDK 动态代理只能代理接口？生成的代理类已经继承了 `java.lang.reflect.Proxy`，Java 是单继承，不能再继承目标类，只能通过实现接口来“长得像”目标对象。
- invoke 的 proxy 参数是什么？就是这里的 this，即代理对象实例。
- 哪些方法会被拦截？接口中声明的方法，加上 Object 的 `hashCode`、`equals`、`toString`。目标类自己新增的、接口里没有的方法，代理对象上根本调不到。
- 调用流程：调用方 → `$Proxy0.send()` → `h.invoke(this, m3, args)` → 前置逻辑 → `method.invoke(target, args)` 反射调用 `SmsServiceImpl.send()` → 后置逻辑 → 返回结果。
- 如何查看生成的代理类：JDK 8 加 JVM 参数 `-Dsun.misc.ProxyGenerator.saveGeneratedFiles=true`；JDK 9 及以后改为 `-Djdk.proxy.ProxyGenerator.saveGeneratedFiles=true`。

### 3.2 CGLIB 动态代理机制

#### 3.2.1 介绍
一句话总结：CGLIB 在运行时用 ASM 生成目标类的子类作为代理，重写父类的可重写方法，把调用转给 `MethodInterceptor.intercept()`，因此不要求目标类实现接口。

详细解释：
- 为什么需要 CGLIB：JDK 动态代理最致命的问题是只能代理实现了接口的类。目标类没有接口时，用 CGLIB 解决。
- CGLIB 是什么：Code Generation Library，一个基于 ASM 的字节码生成库，允许在运行时修改和动态生成字节码。它通过继承实现代理。
- Spring 中的选择规则：Spring AOP 中，目标对象实现了接口时默认用 JDK 动态代理，否则用 CGLIB；设置 `proxyTargetClass=true` 时强制用 CGLIB。Spring Boot 2.0 起默认 `spring.aop.proxy-target-class=true`，即实现了接口也默认走 CGLIB。Spring 3.2 起已把 CGLIB 重新打包进 spring-core（包名 `org.springframework.cglib`），使用 Spring 时无需额外引入依赖。
- 两个核心：`MethodInterceptor` 接口（写增强逻辑）和 `Enhancer` 类（生成代理类）。

你需要自定义 MethodInterceptor 并重写 intercept 方法，intercept 用于拦截并增强被代理类的方法。

```java
public interface MethodInterceptor extends Callback {
    // 拦截被代理类中的方法
    public Object intercept(Object obj, java.lang.reflect.Method method, Object[] args,
                            MethodProxy proxy) throws Throwable;
}
```

| 参数 | 含义 |
| --- | --- |
| `obj` | 代理对象本身（CGLIB 生成的子类实例），不是原始目标对象 |
| `method` | 被拦截的方法（需要增强的方法） |
| `args` | 方法入参 |
| `proxy` | `MethodProxy`，用于调用原始方法；`invokeSuper` 走 FastClass 按索引直接调用，避免反射开销 |

通过 Enhancer 类动态生成被代理类的子类；代理对象调用方法时，实际执行的是 MethodInterceptor 中的 intercept 方法。

#### 3.2.2 CGLIB 动态代理类使用步骤
1. 定义一个类（无需实现接口）。
2. 自定义 MethodInterceptor 并重写 intercept 方法，intercept 用于拦截增强被代理类的方法，和 JDK 动态代理中的 invoke 方法类似。
3. 通过 Enhancer 类的 create() 创建代理类。

#### 3.2.3 代码示例
不同于 JDK 动态代理不需要额外依赖，CGLIB 属于开源项目，单独使用时需要手动添加依赖：

本项目已在 [pom.xml](../pom.xml) 中声明 CGLIB 依赖，可在 `JavaBasic` 目录执行 `mvn compile` 编译示例。

```xml
<dependency>
  <groupId>cglib</groupId>
  <artifactId>cglib</artifactId>
  <version>3.3.0</version>
</dependency>
```

JDK 版本注意：原版 cglib 已不再维护。它通过反射调用 ClassLoader.defineClass 定义类，在 JDK 17 及以上默认被强封装拦下，运行时需加 JVM 参数 `--add-opens java.base/java.lang=ALL-UNNAMED`。新项目一般使用 Spring 内置的 CGLIB 或 Byte Buddy。

实现一个使用阿里云发送短信的类：

```java
package github.StudyBlog.dynamicProxy.cglibDynamicProxy;

public class AliSmsService {
    public String send(String message) {
        System.out.println("send message:" + message);
        return message;
    }
}
```

自定义 MethodInterceptor（方法拦截器）：

```java
import net.sf.cglib.proxy.MethodInterceptor;
import net.sf.cglib.proxy.MethodProxy;

import java.lang.reflect.Method;

/**
 * 自定义 MethodInterceptor
 */
public class DebugMethodInterceptor implements MethodInterceptor {

    /**
     * @param o           代理对象本身（注意不是原始对象，如果使用 method.invoke(o, args) 会导致循环调用）
     * @param method      被拦截的方法（需要增强的方法）
     * @param args        方法入参
     * @param methodProxy 高性能的方法调用机制，避免反射开销
     */
    @Override
    public Object intercept(Object o, Method method, Object[] args, MethodProxy methodProxy) throws Throwable {
        // 调用方法之前，我们可以添加自己的操作
        System.out.println("before method " + method.getName());
        // 调用父类（即原始类 AliSmsService）的方法实现
        Object object = methodProxy.invokeSuper(o, args);
        // 调用方法之后，我们同样可以添加自己的操作
        System.out.println("after method " + method.getName());
        return object;
    }
}
```

获取代理类：

```java
import net.sf.cglib.proxy.Enhancer;

public class CglibProxyFactory {

    public static Object getProxy(Class<?> clazz) {
        // 创建动态代理增强类
        Enhancer enhancer = new Enhancer();
        // 设置类加载器
        enhancer.setClassLoader(clazz.getClassLoader());
        // 设置被代理类（生成的代理类将继承它）
        enhancer.setSuperclass(clazz);
        // 设置方法拦截器
        enhancer.setCallback(new DebugMethodInterceptor());
        // 创建代理类实例（会调用父类的无参构造器）
        return enhancer.create();
    }
}
```

实际使用：

```java
AliSmsService aliSmsService = (AliSmsService) CglibProxyFactory.getProxy(AliSmsService.class);
aliSmsService.send("java");
```

控制台输出：

```text
before method send
send message:java
after method send
```

与 JDK 版的关键区别： 返回值可以直接强转成 AliSmsService，因为代理类就是它的子类（类名形如 AliSmsService$$EnhancerByCGLIB$$xxxx）。

#### 3.2.4 invokeSuper 与常见陷阱
| 在 intercept 中的写法 | 结果 |
| --- | --- |
| `methodProxy.invokeSuper(o, args)` | 正确：调用父类（原始类）的方法实现，走 FastClass，无反射 |
| `methodProxy.invoke(o, args)` | 错误：o 是代理对象，再次进入 intercept，无限递归 → StackOverflowError |
| `method.invoke(o, args)` | 错误：同上，反射调用代理对象的方法，仍会被拦截，循环调用 |
| `methodProxy.invoke(target, args)` | 可行：调用另一个持有的原始目标对象，Spring 的 CGLIB 代理就是这种“代理 + 独立 target”的结构 |

不能代理的情况（都源于“继承 + 重写”）：
- final 类：无法被继承，`Enhancer.create()` 直接抛 `IllegalArgumentException`。
- final 方法：无法被重写，不会报错，但调用时直接执行原方法，增强逻辑悄悄失效。
- private 方法、static 方法：子类无法重写，同样不会被拦截。
- 构造器：`create()` 需要调用父类构造器，父类需有可访问的无参构造器，或使用 `create(Class[] argumentTypes, Object[] arguments)` 指定构造参数。

### 3.3 JDK 动态代理和 CGLIB 动态代理对比
一句话总结：JDK 动态代理是官方的，动态生成一个接口的实现类作为代理，要求目标类实现接口；CGLIB 是第三方的，动态生成一个目标类的子类作为代理，不需要接口，但因为是继承，不能代理 final 类，final、private 方法也不会被代理。
左边 $Proxy0 与 SmsServiceImpl 同为 SmsService 的实现类，增强逻辑经 InvocationHandler 反射调用目标对象；右边代理类直接继承 AliSmsService，经 MethodInterceptor 用 invokeSuper() 回到父类的原方法。

![JDK 动态代理与 CGLIB 代理结构对比](../img/javabasic010.png)

| 对比维度 | JDK 动态代理 | CGLIB 动态代理 |
| --- | --- | --- |
| 来源 | JDK 自带（java.lang.reflect），无需依赖 | 第三方库，基于 ASM；Spring 已内置 |
| 实现原理 | 生成实现目标接口的类，extends Proxy implements 接口 | 生成目标类的子类，重写可重写的方法 |
| 前提条件 | 目标类必须实现接口 | 目标类不能是 final，需有可访问的构造器 |
| 不能代理的方法 | 接口中没有声明的方法 | final、private、static 方法 |
| 核心 API | `Proxy.newProxyInstance()` + `InvocationHandler.invoke()` | `Enhancer.create()` + `MethodInterceptor.intercept()` |
| 调用原始方法 | `method.invoke(target, args)`，反射调用 | `methodProxy.invokeSuper(obj, args)`，FastClass 按索引调用 |
| 代理对象可强转为 | 接口类型 | 目标类本身（子类可向上转型） |
| 效率 | 生成代理类更快；整体多数情况下更优，且随 JDK 版本升级优势更明显 | 首次生成子类和 FastClass 开销更大 |
| Spring AOP 中 | 目标实现了接口时默认使用（Spring Framework） | 目标无接口，或 `proxyTargetClass=true` 时使用；Spring Boot 2.0 起默认 |

要点：选型主要看目标类有没有接口、是否需要按类注入，而不是性能；现代 JDK 下两者的调用开销差距已经很小。

## 4. 静态代理和动态代理的对比
一句话总结：两者的核心差异在于代理关系的确定时机（编译期 vs 运行期）、实现灵活性和维护成本。

| 对比维度 | 静态代理（Static Proxy） | 动态代理（Dynamic Proxy） |
| --- | --- | --- |
| 代理关系确定时机 | 编译期：编译后生成固定的 `.class` 文件 | 运行期：动态生成代理类字节码并加载到 JVM |
| 实现方式 | 编译前手动编写代理类，通过组合持有目标对象并委托调用 | 无需手写具体代理类，增强逻辑统一封装在 `InvocationHandler` / `MethodInterceptor` 中 |
| 接口依赖 | 不是必须；常见写法是代理类与目标类实现同一接口，也可以用继承目标类的方式 | JDK 动态代理必须面向接口；CGLIB 等子类代理面向可继承的类 |
| 代码量与维护性 | 目标类越多代理类越多；接口新增方法时，目标类与代理类都要同步修改 | 一份增强逻辑可复用于任意多个类；接口新增方法时，只需目标类实现，代理逻辑不用改 |
| 性能 | 直接方法调用，无额外开销 | 首次生成代理类有开销；之后每次调用多一层 invoke / intercept 转发 |
| 核心优势 | 实现简单、逻辑直观，无框架依赖 | 灵活、复用性高，减少重复代码，适合通用横切逻辑 |
| 典型应用场景 | 少量固定类的增强、学习代理结构 | Spring AOP、RPC 框架（如 Dubbo）、MyBatis Mapper 接口代理 |

补充：MyBatis 中只写 Mapper 接口、不写实现类就能调用，正是因为 MyBatis 用 JDK 动态代理为 Mapper 接口生成了代理对象（MapperProxy），在 invoke 中根据方法找到对应 SQL 并执行。

## 5. 总结
本文介绍了代理模式的两种实现：静态代理和动态代理；涵盖静态代理与动态代理的实战、两者的区别，以及 JDK 动态代理与 CGLIB 动态代理的区别。文中源码见 guide-rpc-framework-learning / proxy。