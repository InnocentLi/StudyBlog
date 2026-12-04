package BackEnd.Java.JavaBasic.src;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.HashSet;
import java.util.TreeSet;

/**
 * BigDecimal 基础概念与常用操作示例。
 */
class BigDecimalDemo {

    public static void main(String[] args) {
        demonstrateFloatingPointPrecision();
        demonstrateCreation();
        demonstrateArithmetic();
        demonstrateRounding();
        demonstrateComparison();
        demonstrateCollections();
        demonstrateBigDecimalUtil();
    }
    // 演示浮点数精度问题
    private static void demonstrateFloatingPointPrecision() {
        System.out.println("=== 浮点数精度问题 ===");
        float a = 2.0f - 1.9f;
        float b = 1.8f - 1.7f;
        System.out.println("2.0f - 1.9f = " + a);
        System.out.println("1.8f - 1.7f = " + b);
        System.out.println("float == 比较结果：" + (a == b));
        System.out.println("double 0.1 + 0.2 = " + (0.1 + 0.2));

        BigDecimal left = new BigDecimal("1.0").subtract(new BigDecimal("0.9"));
        BigDecimal right = new BigDecimal("0.9").subtract(new BigDecimal("0.8"));
        System.out.println("BigDecimal 比较结果：" + left.compareTo(right));
    }
    // 演示 BigDecimal 的创建方式
    private static void demonstrateCreation() {
        System.out.println("\n=== BigDecimal 创建方式 ===");
        System.out.println("new BigDecimal(double)："
                + new BigDecimal(0.1));
        System.out.println("new BigDecimal(String)："
                + new BigDecimal("0.1"));
        System.out.println("BigDecimal.valueOf(double)："
                + BigDecimal.valueOf(0.1));

        BigDecimal value = new BigDecimal("123.4500");
        System.out.println("123.4500 的 scale：" + value.scale());
        System.out.println("123.4500 的 precision：" + value.precision());

        BigDecimal total = new BigDecimal("1.0");
        total.add(new BigDecimal("2"));
        System.out.println("忘记接收 add 结果：" + total);
        total = total.add(new BigDecimal("2"));
        System.out.println("接收 add 结果：" + total);
    }
    // 演示 BigDecimal 的加减乘除操作
    private static void demonstrateArithmetic() {
        System.out.println("\n=== 加减乘除 ===");
        BigDecimal a = new BigDecimal("1.0");
        BigDecimal b = new BigDecimal("0.9");
        System.out.println("add：" + a.add(b));
        System.out.println("subtract：" + a.subtract(b));
        System.out.println("multiply：" + a.multiply(b));

        try {
            System.out.println(a.divide(b));
        } catch (ArithmeticException exception) {
            System.out.println("精确除法异常：" + exception.getMessage());
        }

        System.out.println("显式除法：" +
                a.divide(b, 2, RoundingMode.HALF_UP));
        System.out.println("除数为零：");
        try {
            a.divide(BigDecimal.ZERO);
        } catch (ArithmeticException exception) {
            System.out.println(exception.getMessage());
        }
    }

    // 演示 BigDecimal 的舍入和小数位处理
    private static void demonstrateRounding() {
        System.out.println("\n=== 舍入和小数位 ===");
        BigDecimal value = new BigDecimal("1.2550");
        System.out.println("HALF_DOWN：" +
                value.setScale(2, RoundingMode.HALF_DOWN));
        System.out.println("HALF_UP：" +
                value.setScale(2, RoundingMode.HALF_UP));
        System.out.println("HALF_EVEN：" +
                value.setScale(2, RoundingMode.HALF_EVEN));

        try {
            System.out.println(new BigDecimal("1.255").setScale(2));
        } catch (ArithmeticException exception) {
            System.out.println("减少小数位且未指定舍入规则：" +
                    exception.getMessage());
        }

        System.out.println("增加小数位：" +
                new BigDecimal("1.2").setScale(3));
        System.out.println("toString：" +
                new BigDecimal("100").stripTrailingZeros());
        System.out.println("toPlainString：" +
                new BigDecimal("100").stripTrailingZeros().toPlainString());
    }

    private static void demonstrateComparison() {
        System.out.println("\n=== 比较和判等 ===");
        BigDecimal one = new BigDecimal("1");
        BigDecimal oneDotZero = new BigDecimal("1.0");
        System.out.println("equals(1, 1.0)：" + one.equals(oneDotZero));
        System.out.println("compareTo(1, 1.0)：" +
                one.compareTo(oneDotZero));

        BigDecimal amount = new BigDecimal("-1.0");
        System.out.println("amount.signum()：" + amount.signum());
        System.out.println("amount > 0：" +
                (amount.compareTo(BigDecimal.ZERO) > 0));
    }

    // 演示 BigDecimal 在集合中的行为
    private static void demonstrateCollections() {
        System.out.println("\n=== HashSet 和 TreeSet ===");
        BigDecimal one = new BigDecimal("1");
        BigDecimal oneDotZero = new BigDecimal("1.0");

        HashSet<BigDecimal> hashSet =
                new HashSet<>(Arrays.asList(one, oneDotZero));
        TreeSet<BigDecimal> treeSet =
                new TreeSet<>(Arrays.asList(one, oneDotZero));

        System.out.println("HashSet 大小：" + hashSet.size());
        System.out.println("TreeSet 大小：" + treeSet.size());

        BigDecimal normalized = oneDotZero.stripTrailingZeros();
        System.out.println("stripTrailingZeros 后 equals(1)：" +
                normalized.equals(one));
    }

    // 演示 BigDecimal 的工具方法
    private static void demonstrateBigDecimalUtil() {
        System.out.println("\n=== BigDecimal 工具方法示例 ===");
        System.out.println("0.1 + 0.2：" +
                BigDecimalUtil.add(0.1, 0.2));
        System.out.println("1.0 - 0.9：" +
                BigDecimalUtil.subtract(1.0, 0.9));
        System.out.println("1.1 * 3：" +
                BigDecimalUtil.multiply(1.1, 3));
        System.out.println("10 / 3：" +
                BigDecimalUtil.divide(10, 3));
        System.out.println("round(2.345, 2)：" +
                BigDecimalUtil.round(2.345, 2));
        System.out.println("round(2.355, 2)：" +
                BigDecimalUtil.round(2.355, 2));
    }

    /**
     * 只保证 double 运算过程不额外引入十进制误差。
     * 涉及金额时应从参数和数据库字段开始全程使用 BigDecimal。
     */
    private static final class BigDecimalUtil {
        private static final int DEFAULT_DIVIDE_SCALE = 10;

        private BigDecimalUtil() {
        }

        private static double add(double left, double right) {
            return decimal(left).add(decimal(right)).doubleValue();
        }

        private static double subtract(double left, double right) {
            return decimal(left).subtract(decimal(right)).doubleValue();
        }

        private static double multiply(double left, double right) {
            return decimal(left).multiply(decimal(right)).doubleValue();
        }

        private static double divide(double left, double right) {
            return divide(left, right, DEFAULT_DIVIDE_SCALE);
        }

        private static double divide(double left, double right, int scale) {
            if (scale < 0) {
                throw new IllegalArgumentException("scale 不能为负数");
            }
            return decimal(left)
                    .divide(decimal(right), scale, RoundingMode.HALF_EVEN)
                    .doubleValue();
        }

        private static double round(double value, int scale) {
            if (scale < 0) {
                throw new IllegalArgumentException("scale 不能为负数");
            }
            return decimal(value)
                    .setScale(scale, RoundingMode.HALF_EVEN)
                    .doubleValue();
        }

        private static BigDecimal decimal(double value) {
            return BigDecimal.valueOf(value);
        }
    }
}
