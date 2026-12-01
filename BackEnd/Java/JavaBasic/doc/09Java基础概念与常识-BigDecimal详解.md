# 09. BigDecimal 详解

## 1. 浮点数运算为什么会丢失精度
> **一句话：** float/double 按 IEEE 754 用有限位二进制存小数，大多数十进制小数（如 0.1、0.2）在二进制下是无限循环小数，只能舍入存储，所以运算结果会有误差。

```java
float a = 2.0f - 1.9f;
float b = 1.8f - 1.7f;
System.out.println(a);      // 0.100000024
System.out.println(b);      // 0.099999905
System.out.println(a == b); // false
```

```java
System.out.println(0.1 + 0.2); // 0.30000000000000004（double 同样有问题）
```
### 1.1 原因：计算机保存小数的机制
- 计算机是二进制的，表示一个数字时位宽有限。
- 很多十进制小数转成二进制后无限循环，只能舍入为有限位，于是产生误差。
- 能写成有限二进制小数的值（分母是 2 的幂，如 0.5、0.25、0.375）可以被精确表示。
### 1.2 float 和 double 的表示
| 类型 | 位数 | 符号位 | 指数位 | 尾数位 | 十进制有效数字 |
| --- | ---: | ---: | ---: | ---: | --- |
| float | 32 | 1 | 8 | 23 | 约 6~9 位 |
| double | 64 | 1 | 11 | 52 | 约 15~17 位 |
### 1.3 例：0.2 无法精确转换成二进制
小数部分转二进制用乘 2 取整：不断乘以 2，取出整数部分，从上到下排列就是二进制结果。
```text
0.2 * 2 = 0.4 -> 0
0.4 * 2 = 0.8 -> 0
0.8 * 2 = 1.6 -> 1
0.6 * 2 = 1.2 -> 1
0.2 * 2 = 0.4 -> 0   （回到 0.2，开始循环）
```
因此：

$$
0.2_{10} = 0.001100110011\ldots_2
$$

其中 `0011` 无限循环。
所以 double 里存的 0.2 实际是 0.200000000000000011102230246251565404236316680908203125，只是 Double.toString() 打印时显示成 0.2。
### 1.4 手册规定：浮点数之间的等值判断
《阿里巴巴 Java 开发手册》【强制】：浮点数之间的等值判断，基本数据类型不能用 == 比较，包装数据类型不能用 equals 判断。正确做法有两种：
```java
// 方式 1：指定误差范围，差值在范围内即认为相等
float a = 1.0F - 0.9F;
float b = 0.9F - 0.8F;
float diff = 1e-6F;
if (Math.abs(a - b) < diff) {
    System.out.println("true");
}
```

```java
// 方式 2：用 BigDecimal 定义值，再做运算和比较
BigDecimal x = new BigDecimal("1.0").subtract(new BigDecimal("0.9"));
BigDecimal y = new BigDecimal("0.9").subtract(new BigDecimal("0.8"));
System.out.println(x.compareTo(y)); // 0
```
> **面试回答：** float 和 double 是按 IEEE 754 用二进制存储的，位数有限。像 0.1、0.2 这样的十进制小数换成二进制是无限循环的，只能截断舍入，所以 2.0f-1.9f 得到 0.100000024，不等于 1.8f-1.7f。因此浮点数不能用 == 或 equals 判等，要么给一个误差范围比较，要么用 BigDecimal。
## 2. BigDecimal 介绍
> **一句话：** BigDecimal 用「BigInteger 非标度值 + int 标度（scale）」精确表示任意十进制数，并提供可显式指定精度和舍入规则的运算；它是不可变对象，涉及金额等要求精确小数结果的业务一般都用它。
### 2.1 内部结构
$$
\text{value} = \text{unscaledValue} \times 10^{-\text{scale}}
$$
| 字段 | 含义 | `new BigDecimal("123.4500")` |
| --- | --- | ---: |
| `intVal`（`BigInteger`） | 非标度值（`unscaledValue`），即去掉小数点后的整数 | 1234500 |
| `scale`（`int`） | 标度：小数点后的位数；为负数时表示乘以 10 的幂 | 4 |
| `precision`（`int`） | 精度：非标度值的十进制位数 | 7 |
| `intCompact`（`long`） | 非标度值能放进 `long` 时用它存，避免创建 `BigInteger`，提升性能 | 1234500 |
- 实现依赖 BigInteger（用来操作大整数），区别在于 BigDecimal 加入了**小数位（scale）**的概念。
- 因为底数是 10 而不是 2，所以 0.1 就是 1 × 10^-1，能精确表示，不存在二进制循环小数的问题。
- scale 可以为负：new BigDecimal("1E+3") 的非标度值是 1、scale 是 -3。
### 2.2 不可变（Immutable）
BigDecimal 和 String 一样是不可变类，add、setScale 等方法都返回新对象，不会修改原对象。忘记接收返回值是常见 bug：
```java
BigDecimal total = new BigDecimal("1.0");
total.add(new BigDecimal("2"));          // 结果被丢弃
System.out.println(total);               // 1.0

total = total.add(new BigDecimal("2"));  // 正确写法
System.out.println(total);               // 3.0
```
不可变也带来了线程安全：同一个 BigDecimal 实例可以在多线程间共享。
### 2.3 BigDecimal 仍然会发生舍入的情形
BigDecimal 能「精确表示」十进制数，但不代表所有运算都无损。以下情况仍可能舍入：
1.  使用有限精度的 MathContext 运算，例如 divide(x, MathContext.DECIMAL64) 只保留 16 位有效数字。
2.  执行需要舍入的除法，例如 divide(divisor, scale, roundingMode)。
3.  调用 setScale 减少小数位。
4.  用 new BigDecimal(double) 创建时，传入的 double 本身已经不精确（见下一节）。
5.  把结果转回 doubleValue() / floatValue()。
> **面试回答：** BigDecimal 内部用一个 BigInteger 存非标度值，再用 scale 表示小数点位置，数值等于 unscaledValue × 10 的负 scale 次方。因为是十进制表示，所以 0.1 这种数能精确保存。它是不可变类，每次运算都返回新对象。不过在指定 MathContext、除不尽需要舍入、setScale 或转回 double 时，仍然会有舍入。
## 3. BigDecimal 常见方法
### 3.1 创建
> **一句话：** 用 new BigDecimal(String) 或 BigDecimal.valueOf(double) 创建，禁止用 new BigDecimal(double)，因为后者会把 double 里已经不精确的二进制值原样搬进来。
《阿里巴巴 Java 开发手册》【强制】：禁止使用构造方法 BigDecimal(double) 把 double 值转化为 BigDecimal 对象。BigDecimal(double) 存在精度损失风险，在精确计算或值比较场景中可能导致业务逻辑异常。优先推荐入参为 String 的构造方法，或使用 BigDecimal.valueOf()。
```java
System.out.println(new BigDecimal(0.1));
// 0.1000000000000000055511151231257827021181583404541015625
System.out.println(new BigDecimal(0.1F));
// 0.100000001490116119384765625

System.out.println(new BigDecimal("0.1"));   // 0.1
System.out.println(BigDecimal.valueOf(0.1));  // 0.1
```
| 创建方式 | 结果 | 原理 | 建议 |
| --- | --- | --- | --- |
| `new BigDecimal("0.1")` | `0.1` | 直接按字符串解析十进制数，完全精确 | 首选 |
| `BigDecimal.valueOf(0.1)` | `0.1` | 内部是 `new BigDecimal(Double.toString(val))`；输出能唯一还原该 `double` 的最短十进制串 | 已有 `double` 时使用 |
| `BigDecimal.valueOf(long)` | 整数，`scale = 0` | 直接用 `long` 构造，有缓存（0~10） | 整数使用 |
| `new BigDecimal(0.1)` | `0.1000000000000000055511151231257827021181583404541015625` | 精确展开 `double` 的二进制值 | 禁止 |
```java
// BigDecimal.valueOf(double) 源码
public static BigDecimal valueOf(double val) {
    return new BigDecimal(Double.toString(val));
}
```
使用 valueOf(double) 的注意点：
- 它只能还原 double 的「打印值」，如果 double 本身是计算结果，误差已经存在：BigDecimal.valueOf(0.1 + 0.2) 得到 0.30000000000000004。所以要在入口处就用 BigDecimal，而不是算完再转。
- 传入 float 会先拓宽成 double：BigDecimal.valueOf(0.1f) 得到 0.10000000149011612。float 应写成 new BigDecimal(Float.toString(f))。
- 结果的 scale 跟随 Double.toString：BigDecimal.valueOf(100.0) 是 100.0（scale = 1），与 new BigDecimal("100") 用 equals 比较为 false。
> **面试回答：** 推荐用 String 构造方法或 BigDecimal.valueOf。不能用 new BigDecimal(double)，因为 0.1 这个 double 在内存里本来就是 0.1000000000000000055…，这个构造方法会把这个不精确的值完整地转过来。valueOf 内部先调用 Double.toString，得到的是 "0.1" 这样的最短表示，再按字符串构造，所以结果是 0.1。
### 3.2 加减乘除
> **一句话：** add / subtract / multiply 结果总是精确的；divide 不指定舍入规则时要求结果能精确表示，除不尽会抛 ArithmeticException，所以允许舍入的业务必须显式指定 scale 和 RoundingMode。
```java
BigDecimal a = new BigDecimal("1.0");
BigDecimal b = new BigDecimal("0.9");
System.out.println(a.add(b));       // 1.9
System.out.println(a.subtract(b));  // 0.1
System.out.println(a.multiply(b));  // 0.90
System.out.println(a.divide(b));    // 无法除尽，抛出 ArithmeticException：
                                    // Non-terminating decimal expansion; no exact representable decimal result.
System.out.println(a.divide(b, 2, RoundingMode.HALF_UP)); // 1.11
```
结果的 scale 规则（决定了打印出来有几位小数）：
| 运算 | 结果 `scale` | 例子 |
| --- | --- | --- |
| `add` / `subtract` | `max(a.scale, b.scale)` | `1.0 + 0.25 = 1.25` |
| `multiply` | `a.scale + b.scale` | `1.0 × 0.9 = 0.90` |
| `divide(b)`（精确除法） | 首选 `a.scale − b.scale`，不够时自动加位直到精确 | `1.00 ÷ 2 = 0.50`；`1 ÷ 4 = 0.25` |
| `divide(b, scale, mode)` | 指定的 `scale` | `1.0 ÷ 0.9 = 1.11`（`scale = 2`） |
| `divide(b, MathContext)` | 由有效数字位数决定 | `1 ÷ 3 = 0.3333333333333333`（`DECIMAL64`，16 位） |
divide 的重载怎么选：
- 要求结果精确：用不指定舍入规则的 divide(BigDecimal divisor)；结果无法精确表示时抛 ArithmeticException。
- 允许舍入：用 divide(BigDecimal divisor, int scale, RoundingMode roundingMode)，显式给出保留位数和舍入规则。
- RoundingMode.UNNECESSARY 用于断言结果无需舍入，实际需要舍入时同样抛 ArithmeticException。
- 除数为 0 时任何重载都抛 ArithmeticException: Division by zero。
```java
public BigDecimal divide(BigDecimal divisor, int scale, RoundingMode roundingMode)
```
scale 表示保留几位小数，roundingMode 表示舍入规则。早期还有 divide(BigDecimal, int, int) 搭配 BigDecimal.ROUND_HALF_UP 等 int 常量的写法，从 Java 9 起这些常量和重载已标记为 @Deprecated，应统一使用 RoundingMode 枚举。
### 3.3 舍入模式 RoundingMode
各模式对同一组数保留 0 位小数（setScale(0, mode)）的结果：
| 模式 | 规则 | 5.5 | 2.5 | 1.6 | 1.1 | -1.1 | -1.6 | -2.5 | -5.5 |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `UP` | 远离 0 方向进位 | 6 | 3 | 2 | 2 | -2 | -2 | -3 | -6 |
| `DOWN` | 向 0 方向截断 | 5 | 2 | 1 | 1 | -1 | -1 | -2 | -5 |
| `CEILING` | 向正无穷方向 | 6 | 3 | 2 | 2 | -1 | -1 | -2 | -5 |
| `FLOOR` | 向负无穷方向 | 5 | 2 | 1 | 1 | -2 | -2 | -3 | -6 |
| `HALF_UP` | 四舍五入，5 远离 0 | 6 | 3 | 2 | 1 | -1 | -2 | -3 | -6 |
| `HALF_DOWN` | 五舍六入，5 向 0 | 5 | 2 | 2 | 1 | -1 | -2 | -2 | -5 |
| `HALF_EVEN` | 四舍六入五成双（银行家舍入），5 时看前一位，凑成偶数 | 6 | 2 | 2 | 1 | -1 | -2 | -2 | -6 |
| `UNNECESSARY` | 断言不需要舍入 | 异常 | 异常 | 异常 | 异常 | 异常 | 异常 | 异常 | 异常 |
- 正数时 UP 和 CEILING 相同、DOWN 和 FLOOR 相同；负数时相反。
- HALF_* 三种只在「恰好是 5」时有区别，其余情况都是四舍五入。
- HALF_EVEN 让 5 一半进一半舍，大量数据累加时舍入误差能相互抵消，统计和金融计算常用；java.math 中 MathContext.DECIMAL32/64/128 默认也是 HALF_EVEN。
> **面试回答：** 加减乘结果都是精确的，乘法结果的 scale 是两个数 scale 之和。除法如果不指定舍入，除不尽时会抛 ArithmeticException，所以业务上一般用 divide(divisor, scale, RoundingMode) 明确保留位数和舍入方式。常用的舍入模式是 HALF_UP（四舍五入）和 HALF_EVEN（四舍六入五成双，又叫银行家舍入，累积误差更小）。
### 3.4 大小比较
> **一句话：** 用 a.compareTo(b) 比较大小，只比数值不比 scale，返回 -1 / 0 / 1。
| `a.compareTo(b)` 返回值 | 含义 |
| ---: | --- |
| -1 | `a` 小于 `b` |
| 0 | `a` 等于 `b` |
| 1 | `a` 大于 `b` |
```java
BigDecimal a = new BigDecimal("1.0");
BigDecimal b = new BigDecimal("0.9");
System.out.println(a.compareTo(b)); // 1

// 常用写法：判断正负、判断是否为 0
if (amount.compareTo(BigDecimal.ZERO) > 0) { /* 正数 */ }
if (amount.signum() == 0) { /* 等于 0，0.00 也成立 */ }
```
推荐写成 a.compareTo(b) > 0、== 0、< 0 的形式，读起来就是 a > b、a == b、a < b。另有 max(b) / min(b) 直接取较大 / 较小值。
### 3.5 保留几位小数
> **一句话：** 用 setScale(newScale, roundingMode) 设置保留几位小数和舍入规则；不传舍入规则时只能增加位数或去掉末尾的 0，一旦需要舍入就抛异常。
```java
BigDecimal m = new BigDecimal("1.255433");
BigDecimal n = m.setScale(3, RoundingMode.HALF_DOWN);
System.out.println(n); // 1.255（舍去的是 0.000433，不到一半，直接舍）

// 恰好是 5 时三种 HALF 模式才有区别
BigDecimal p = new BigDecimal("1.2550");
System.out.println(p.setScale(2, RoundingMode.HALF_DOWN)); // 1.25
System.out.println(p.setScale(2, RoundingMode.HALF_UP));   // 1.26
System.out.println(p.setScale(2, RoundingMode.HALF_EVEN)); // 1.26（前一位 5 是奇数，进位成偶数）

new BigDecimal("1.2").setScale(3);   // 1.200，增加位数不需要舍入
new BigDecimal("1.255").setScale(2); // ArithmeticException: Rounding necessary
```
输出字符串时注意科学计数法： toString() 在指数较小或 scale 为负时会输出科学计数法，给用户展示或拼接报文时应使用 toPlainString()。
| 值 | `toString()` | `toPlainString()` |
| --- | --- | --- |
| `new BigDecimal("0.0000001")` | `1E-7` | `0.0000001` |
| `new BigDecimal("100").stripTrailingZeros()` | `1E+2` | `100` |
> **面试回答：** 比较大小用 compareTo，返回 -1、0、1，它只比较数值。保留小数用 setScale，并且要传 RoundingMode，否则需要舍入时会抛 ArithmeticException。转字符串展示时用 toPlainString，避免出现 1E-7 这样的科学计数法。
### 3.6 BigDecimal 等值比较问题
> **一句话：** equals() 同时比较数值和精度（scale），1 和 1.0 会被判为不等；判断数值是否相等必须用 compareTo() == 0。
《阿里巴巴 Java 开发手册》【强制】：BigDecimal 的等值比较应使用 compareTo() 方法，而不是 equals() 方法。equals() 会比较值和精度（1.0 与 1.00 返回 false），而 compareTo() 会忽略精度。
```java
BigDecimal a = new BigDecimal("1");
BigDecimal b = new BigDecimal("1.0");
System.out.println(a.equals(b));    // false
System.out.println(a.compareTo(b)); // 0
```
1 的 scale 是 0，1.0 的 scale 是 1，所以 a.equals(b) 为 false。equals() 的实现（JDK 源码，细节各版本略有不同）：
```java
@Override
public boolean equals(Object x) {
    if (!(x instanceof BigDecimal xDec))
        return false;
    if (x == this)
        return true;
    if (scale != xDec.scale)   // scale 不同直接返回 false
        return false;
    // …… scale 相同再比较非标度值
}
```
| 方法 | 比较内容 | `1` vs `1.0` | 适用场景 |
| --- | --- | --- | --- |
| `equals()` | 数值 + `scale` | `false` | 一般不用于业务判等 |
| `compareTo()` | 只比数值 | `0` | 判断相等、比较大小 |
| `hashCode()` | 由非标度值和 `scale` 计算，与 `equals()` 一致 | `31` vs `311` | 作为 `HashMap` / `HashSet` 的键 |
#### 3.6.1 集合里的陷阱
BigDecimal 是「自然排序（compareTo）与 equals 不一致」的典型例子，Comparable 的 Javadoc 里也专门提到了它。结果是基于哈希和基于排序的集合表现不同：
```java
List<BigDecimal> list = Arrays.asList(new BigDecimal("1"), new BigDecimal("1.0"));
System.out.println(new HashSet<>(list).size()); // 2：用 hashCode + equals 去重
System.out.println(new TreeSet<>(list).size()); // 1：用 compareTo 去重
```
需要用 BigDecimal 做 HashMap / HashSet 的键时，先用 stripTrailingZeros() 去掉末尾的 0，或统一 setScale 到固定位数，让数值相同的对象 scale 也相同：
```java
new BigDecimal("1.0").stripTrailingZeros().equals(new BigDecimal("1")); // true
new BigDecimal("100").stripTrailingZeros();  // 1E+2（scale = -2，展示时记得 toPlainString）
new BigDecimal("0.000").stripTrailingZeros(); // 0（JDK 8 起；更早版本返回 0.000）
```
> **面试回答：** BigDecimal 不能用 equals 判断相等，因为 equals 除了比较数值还比较 scale，new BigDecimal("1") 和 new BigDecimal("1.0") 用 equals 是 false。应该用 compareTo，返回 0 就表示相等。另外 hashCode 也包含 scale，所以放进 HashSet 会当成两个元素，而 TreeSet 只有一个；做键时建议先 stripTrailingZeros 或统一 setScale。
### 3.7 BigDecimal 工具类分享
> **一句话：** 工具类把 double 参数用 BigDecimal.valueOf 转成 BigDecimal 计算、再转回 double，解决「运算过程」的精度问题；除法和取整统一用 RoundingMode.HALF_EVEN（四舍六入五成双）。
网上有一个使用人数比较多的 BigDecimal 工具类，提供了多个静态方法来简化 BigDecimal 的操作。保留规则采用 RoundingMode.HALF_EVEN，即四舍六入五成双（相关 issue #2129）。
```java
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 简化 BigDecimal 计算的小工具类
 */
public class BigDecimalUtil {

    /**
     * 默认除法运算精度
     */
    private static final int DEF_DIV_SCALE = 10;

    private BigDecimalUtil() {
    }

    /**
     * 使用 BigDecimal 进行加法运算，结果转换为 double 时仍可能发生舍入。
     *
     * @param v1 被加数
     * @param v2 加数
     * @return 两个参数的和
     */
    public static double add(double v1, double v2) {
        BigDecimal b1 = BigDecimal.valueOf(v1);
        BigDecimal b2 = BigDecimal.valueOf(v2);
        return b1.add(b2).doubleValue();
    }

    /**
     * 使用 BigDecimal 进行减法运算，结果转换为 double 时仍可能发生舍入。
     *
     * @param v1 被减数
     * @param v2 减数
     * @return 两个参数的差
     */
    public static double subtract(double v1, double v2) {
        BigDecimal b1 = BigDecimal.valueOf(v1);
        BigDecimal b2 = BigDecimal.valueOf(v2);
        return b1.subtract(b2).doubleValue();
    }

    /**
     * 使用 BigDecimal 进行乘法运算，结果转换为 double 时仍可能发生舍入。
     *
     * @param v1 被乘数
     * @param v2 乘数
     * @return 两个参数的积
     */
    public static double multiply(double v1, double v2) {
        BigDecimal b1 = BigDecimal.valueOf(v1);
        BigDecimal b2 = BigDecimal.valueOf(v2);
        return b1.multiply(b2).doubleValue();
    }

    /**
     * 提供（相对）精确的除法运算，当发生除不尽的情况时，精确到
     * 小数点以后 10 位，以后的数字四舍六入五成双。
     *
     * @param v1 被除数
     * @param v2 除数
     * @return 两个参数的商
     */
    public static double divide(double v1, double v2) {
        return divide(v1, v2, DEF_DIV_SCALE);
    }

    /**
     * 提供（相对）精确的除法运算。当发生除不尽的情况时，由 scale 参数指
     * 定精度，以后的数字四舍六入五成双。
     *
     * @param v1    被除数
     * @param v2    除数
     * @param scale 需要精确到小数点以后几位
     * @return 两个参数的商
     */
    public static double divide(double v1, double v2, int scale) {
        if (scale < 0) {
            throw new IllegalArgumentException(
                    "The scale must be a positive integer or zero");
        }
        BigDecimal b1 = BigDecimal.valueOf(v1);
        BigDecimal b2 = BigDecimal.valueOf(v2);
        return b1.divide(b2, scale, RoundingMode.HALF_EVEN).doubleValue();
    }

    /**
     * 使用 HALF_EVEN 规则处理指定小数位。
     *
     * @param v     需要四舍六入五成双的数字
     * @param scale 小数点后保留几位
     * @return 四舍六入五成双后的结果
     */
    public static double round(double v, int scale) {
        if (scale < 0) {
            throw new IllegalArgumentException(
                    "The scale must be a positive integer or zero");
        }
        BigDecimal b = BigDecimal.valueOf(v);
        return b.setScale(scale, RoundingMode.HALF_EVEN).doubleValue();
    }

    /**
     * 转换为 Float，超出 float 精度或范围时可能发生舍入或溢出
     *
     * @param v 需要被转换的数字
     * @return 返回转换结果
     */
    public static float convertToFloat(double v) {
        BigDecimal b = BigDecimal.valueOf(v);
        return b.floatValue();
    }

    /**
     * 转换为 Int，不进行舍入；小数部分会被截断，超出范围时会丢失高位
     *
     * @param v 需要被转换的数字
     * @return 返回转换结果
     */
    public static int convertsToInt(double v) {
        BigDecimal b = BigDecimal.valueOf(v);
        return b.intValue();
    }

    /**
     * 转换为 Long，不进行舍入；小数部分会被截断，超出范围时会丢失高位
     *
     * @param v 需要被转换的数字
     * @return 返回转换结果
     */
    public static long convertsToLong(double v) {
        BigDecimal b = BigDecimal.valueOf(v);
        return b.longValue();
    }

    /**
     * 返回两个数中大的一个值
     *
     * @param v1 需要被对比的第一个数
     * @param v2 需要被对比的第二个数
     * @return 返回两个数中大的一个值
     */
    public static double returnMax(double v1, double v2) {
        BigDecimal b1 = BigDecimal.valueOf(v1);
        BigDecimal b2 = BigDecimal.valueOf(v2);
        return b1.max(b2).doubleValue();
    }

    /**
     * 返回两个数中小的一个值
     *
     * @param v1 需要被对比的第一个数
     * @param v2 需要被对比的第二个数
     * @return 返回两个数中小的一个值
     */
    public static double returnMin(double v1, double v2) {
        BigDecimal b1 = BigDecimal.valueOf(v1);
        BigDecimal b2 = BigDecimal.valueOf(v2);
        return b1.min(b2).doubleValue();
    }

    /**
     * 精确对比两个数字
     *
     * @param v1 需要被对比的第一个数
     * @param v2 需要被对比的第二个数
     * @return 如果两个数一样则返回0，如果第一个数比第二个数大则返回1，反之返回-1
     */
    public static int compareTo(double v1, double v2) {
        BigDecimal b1 = BigDecimal.valueOf(v1);
        BigDecimal b2 = BigDecimal.valueOf(v2);
        return b1.compareTo(b2);
    }
}
```
#### 效果对比

| 运算 | 直接用 `double` | 用工具类 |
| --- | --- | --- |
| `0.1 + 0.2` | `0.30000000000000004` | `add(0.1, 0.2) = 0.3` |
| `1.0 − 0.9` | `0.09999999999999998` | `subtract(1.0, 0.9) = 0.1` |
| `1.1 × 3` | `3.3000000000000003` | `multiply(1.1, 3) = 3.3` |
| `10 ÷ 3` | `3.3333333333333335` | `divide(10, 3) = 3.3333333333` |
| `2.345` 保留 2 位 | — | `round(2.345, 2) = 2.34`（前一位 4 是偶数，舍） |
| `2.355` 保留 2 位 | — | `round(2.355, 2) = 2.36`（前一位 5 是奇数，进） |

使用注意：
- 参数和返回值都是 double，只保证「运算过程」不额外引入误差；返回时 doubleValue() 仍可能舍入，参数如果本身是已有误差的计算结果也无法纠正。
- 涉及金额的核心业务，应从入口（接口参数、数据库 DECIMAL 字段）开始就用 BigDecimal 传递和计算，或用 long 以「分」为单位存储，不要在 double 和 BigDecimal 之间来回转换。
- round 用 setScale(scale, RoundingMode.HALF_EVEN) 实现，和 divide(BigDecimal.ONE, scale, RoundingMode.HALF_EVEN) 结果相同，但语义更直接。
- intValue() / longValue() 会截断小数、溢出时只保留低位（如 3000000000 的 intValue() 是 -1294967296）；需要发现截断或溢出时改用 intValueExact() / longValueExact()，它们会抛 ArithmeticException。
> **面试回答：** 工具类内部用 BigDecimal.valueOf 把 double 转成 BigDecimal 计算，再转回 double，除法和取整用 HALF_EVEN，也就是银行家舍入。但它只能保证计算过程不出误差，输入输出仍是 double。真正处理金额时，我会从参数和数据库字段开始全程使用 BigDecimal，或者用 long 按分存储。
## 4. 总结
许多十进制小数无法用有限位二进制精确表示，因此使用 float 或 double 运算时存在精度丢失的风险。
Java 提供了 BigDecimal 来精确操作十进制小数。BigDecimal 的实现利用了 BigInteger（用来操作大整数），不同的是 BigDecimal 加入了小数位（scale）的概念：数值 = 非标度值 × 10^-scale。
使用时记住四条：用 String 构造或 valueOf 创建，禁止 new BigDecimal(double)；除法显式指定 scale 和 RoundingMode；判等和比较大小用 compareTo，不用 equals；BigDecimal 不可变，运算结果要重新赋值。
