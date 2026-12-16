# Java 基础与面向对象

Java 是一门面向对象的编程语言，运行在 Java 虚拟机（JVM）上，一次编译、到处运行。面试常从基本类型、面向对象三大特性、equals 与 hashCode、接口与抽象类这几处切入，考察的是基本功是否扎实，而不是背定义。

---

## 基本类型与引用类型

Java 有 8 种基本类型：byte、short、int、long、float、double、char、boolean。基本类型的值直接存在栈上，赋值时复制的是值本身；引用类型存的是对象的地址，赋值时复制的是地址，两个变量指向同一个对象。

```java
int a = 10;
int b = a;      // b 得到 a 的一份拷贝，改 b 不影响 a
String s1 = new String("hello");
String s2 = s1; // s1 和 s2 指向同一个对象
```

基本类型都有对应的包装类，例如 Integer、Long、Boolean。包装类参与运算时会自动拆箱和装箱，拆箱一个 null 会抛 NullPointerException，这是常见的坑。Integer 在 -128 到 127 之间有缓存，用 `==` 比较同一个区间内的两个 Integer 可能为 true，超出区间则为 false，所以比较包装类要用 equals。

String 是不可变类，任何修改都会产生新对象；拼接大量字符串时用 StringBuilder，线程安全场景用 StringBuffer。字符串常量池会复用字面量，`new String("a")` 则一定会创建新对象。

---

## 面向对象三大特性

封装是把数据和操作数据的方法放在一个类里，用 private 隐藏内部细节，只通过 public 方法对外提供访问。好处是调用方不用关心实现，内部改动不影响外部，校验逻辑也可以集中在 setter 里做。

继承是子类复用父类的属性和方法，并可以重写父类方法。Java 是单继承，一个类只能有一个直接父类，但可以实现多个接口。继承要慎用：父类改动会影响所有子类，层级太深会让代码难维护，能用组合解决的优先用组合。

多态是指同一个方法调用在运行时表现出不同行为，前提是继承或接口实现加上方法重写。编译时看引用类型，运行时看实际对象类型。典型写法是父类引用指向子类对象，调用重写后的方法。

```java
class Animal {
    void speak() { System.out.println("..."); }
}
class Dog extends Animal {
    @Override
    void speak() { System.out.println("汪汪"); }
}
Animal a = new Dog();
a.speak(); // 输出“汪汪”，运行时决定调用哪个实现
```

重写的要求是方法名、参数列表相同，返回类型兼容，访问权限不能缩小，抛出的受检异常不能扩大。重载是同一个类里方法名相同、参数列表不同，与返回类型无关，编译时就能确定调用哪一个。

---

## equals 与 hashCode

`==` 比较基本类型时比较值，比较引用类型时比较地址。equals 的默认实现和 `==` 一样，比较地址；String、Integer 等类重写了 equals，改为比较内容。

重写 equals 必须同时重写 hashCode，约定是：两个对象 equals 为 true，它们的 hashCode 必须相等。反过来不成立，hashCode 相等不代表 equals 为 true。违反这条约定，对象放进 HashMap、HashSet 后就找不到了。

```java
@Override
public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    User user = (User) o;
    return Objects.equals(id, user.id);
}

@Override
public int hashCode() {
    return Objects.hash(id);
}
```

判断相等的字段要和 hashCode 用到的字段保持一致，参与计算的字段最好是不可变的，否则对象放进集合后再改字段，集合就找不到它了。

---

## 接口与抽象类

接口定义的是“能做什么”，只声明方法，不提供实现（Java 8 之后可以有 default 方法和静态方法）。一个类可以实现多个接口，接口之间也可以继承。抽象类定义的是“是什么”，可以有普通方法、成员变量和构造方法，一个类只能继承一个抽象类。

选择原则很简单：需要表达多种能力、或者不同类之间没有继承关系时用接口；有一组相关类要共享代码和状态时用抽象类。面试常问的例子是 List 接口与 ArrayList、LinkedList：调用方只依赖 List，换实现不用改调用代码。

```java
interface List<E> {
    boolean add(E e);
    E get(int index);
}
```

抽象方法没有方法体，子类必须实现它，除非子类本身也是抽象类。接口里的字段默认是 public static final，抽象类没有这个限制。Java 8 之后接口可以有 default 方法，作用是给老接口加新方法时不破坏已有实现类，但这不是把它当抽象类用的理由。

---

## 不可变对象

不可变对象一旦创建就不能修改，String、Integer、LocalDate 都是典型例子。做到不可变要满足几点：类用 final 修饰、字段全部 private final、构造方法里初始化所有字段、不提供修改字段的方法、返回可变字段时先复制一份。

不可变的好处是线程安全，不用加锁就能在多线程之间共享；可以安全地用作 HashMap 的键；代码更容易推理。缺点是每次修改都要创建新对象，频繁修改的场景会有额外开销，这时用可变对象或构建器更合适。

```java
public final class Point {
    private final int x;
    private final int y;

    public Point(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public int getX() { return x; }
    public int getY() { return y; }
}
```

---

## 异常处理与常用类

Java 的异常分受检异常和非受检异常。受检异常（例如 IOException）必须在编译时处理，要么捕获、要么声明抛出；非受检异常包括运行时异常（例如 NullPointerException、IllegalArgumentException）和错误（Error，例如 OutOfMemoryError），运行时异常通常是程序逻辑问题，错误一般不由应用代码处理。

try-with-resources 是处理需要关闭的资源的推荐写法，实现了 AutoCloseable 接口的对象会在代码块结束时自动关闭，不用再写 finally 去关流，多个资源按声明的逆序关闭。

```java
try (BufferedReader reader = new BufferedReader(new FileReader("data.txt"))) {
    String line = reader.readLine();
} catch (IOException e) {
    // 记录日志或做降级处理，不要空 catch 把异常吞掉
}
```

捕获异常时要遵循几条原则：只捕获能处理的异常，不要用 Exception 一把抓；不要空 catch 块把异常吞掉，至少记一条日志；不要用异常做正常的流程控制，异常的创建成本很高；需要向上传递时，包装成业务异常再抛出，保留原始异常作为 cause。

Java 8 之后的时间 API 在 java.time 包里，LocalDate、LocalDateTime、Instant 都是不可变且线程安全的，替代了线程不安全的 SimpleDateFormat。格式化用 DateTimeFormatter，解析和格式化都用它，不要再在多线程代码里共享 SimpleDateFormat 实例。

Object 类是所有类的父类，除了 equals 和 hashCode，常用的还有 toString。调试时重写 toString 打印关键字段，比直接打印对象地址有用得多。clone 方法用得少，复制对象优先用构造方法或拷贝方法，语义更清晰。需要注意的是，toString 里不要调用可能抛异常或耗时很长的方法，日志里打印对象时它会被频繁调用，写得太重会影响性能，也可能把敏感信息打进日志。

## 常见面试追问

- 为什么 String 设计成不可变：字符串常量池可以复用、用作 HashMap 的键安全、多线程共享不需要同步。
- 重写 equals 后忘记重写 hashCode 会怎样：HashMap 按 hashCode 定位桶，hashCode 不同就找不到对象，哪怕 equals 为 true。
- 接口和抽象类怎么选：看是“能力”还是“身份”，多个不相关类共享能力用接口，一组相关类共享实现用抽象类。
- 组合和继承怎么选：优先组合，继承是强耦合，父类改动会影响所有子类；组合通过接口依赖，更容易替换和测试。
- 基本类型和包装类怎么选：算术运算和集合之外的局部变量优先用基本类型，集合元素、泛型参数和可能为空的字段用包装类。
