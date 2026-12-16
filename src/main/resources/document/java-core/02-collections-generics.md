# 集合框架与泛型

## 一、Java 集合框架概述

Java 集合框架（Collections Framework）用于存储、组织和操作多个对象，主要位于 `java.util` 包中。集合框架将数据结构与操作逻辑分离，提供统一的接口，降低业务代码对具体实现的依赖。

集合体系主要分为两大类：

- Collection：存储单个元素，包括 List、Set、Queue。
- Map：存储键值对，通过 Key 查找 Value。

常见接口及实现：

| 接口 | 主要实现 | 特点 |
|---|---|---|
| List | ArrayList、LinkedList | 有序、允许重复 |
| Set | HashSet、LinkedHashSet、TreeSet | 元素唯一 |
| Map | HashMap、LinkedHashMap、TreeMap | Key 唯一 |
| Queue | ArrayDeque、PriorityQueue | 队列操作 |
| ConcurrentMap | ConcurrentHashMap | 并发键值存储 |

### 1. List、Set、Map 如何选型

List 适用于需要保留插入顺序、允许重复元素、通过索引访问数据的场景。例如订单明细、用户操作记录。

Set 适用于去重场景。例如用户标签集合、唯一编号集合。HashSet 查询效率通常较高，LinkedHashSet 保留插入顺序，TreeSet 按照比较规则排序。

Map 适用于根据唯一标识查找数据。例如用户 ID 对应用户信息、商品编码对应商品对象。

选择集合时，需要考虑数据规模、查询方式、是否允许重复、是否要求排序、是否需要并发访问以及内存开销，而不是简单认为某一种实现始终最快。

## 二、ArrayList 与 LinkedList

### 1. ArrayList 底层原理

ArrayList 底层使用动态数组存储元素，支持随机访问，元素在内存中的引用连续存放。

主要特点：

- 根据索引访问元素，时间复杂度为 O(1)。
- 尾部追加通常为 O(1) 均摊时间。
- 中间插入或删除需要移动后续元素，时间复杂度为 O(n)。
- 扩容需要创建新数组并复制原有元素。

示例：

```java
List<String> list = new ArrayList<>();
list.add("Java");
list.add("Spring");
list.add("MySQL");

String value = list.get(1);
list.remove(0);
```

ArrayList 扩容时，会申请更大的数组并复制旧数组内容。常见实现采用约 1.5 倍增长策略，但具体行为属于实现细节，不应作为所有 Java 实现的绝对保证。

如果能够预估集合容量，可以提前指定初始容量，减少频繁扩容带来的数组复制开销。

### 2. LinkedList 底层原理

LinkedList 基于双向链表实现，每个节点保存前驱节点、后继节点和元素引用。

主要特点：

- 不需要连续内存空间。
- 不支持真正的随机访问，按索引查找需要遍历。
- 已经定位节点后的插入和删除只需要调整指针。
- 每个节点需要额外保存前后节点引用，内存开销较大。

```java
LinkedList<String> list = new LinkedList<>();
list.addFirst("A");
list.addLast("B");
list.removeFirst();
```

LinkedList 同时实现 List 和 Deque，可以用于双端队列。

### 3. 两者如何选择

| 对比维度 | ArrayList | LinkedList |
|---|---|---|
| 底层结构 | 动态数组 | 双向链表 |
| 随机访问 | O(1) | O(n) |
| 尾部添加 | O(1) 均摊 | O(1) |
| 中间插入 | 需要移动元素 | 定位后调整指针 |
| 内存占用 | 相对较低 | 节点额外开销较大 |
| 缓存局部性 | 较好 | 相对较差 |

实际业务中，ArrayList 通常是默认选择。LinkedList 并不意味着所有插入删除都比 ArrayList 快，因为查找插入位置仍然可能需要 O(n) 时间。

## 三、HashMap 底层结构与扩容

### 1. HashMap 的数据结构

HashMap 是基于哈希表实现的键值对集合，允许一个 null Key 和多个 null Value，不保证元素顺序，也不是线程安全的。

其底层主要由数组、链表和红黑树组成。

数组中的每个位置称为桶（Bucket）。根据 Key 的哈希值计算数组索引，将键值对放入对应桶中。

核心思想：

1. 调用 Key 的 hashCode() 获取哈希值。
2. 对哈希值进行扰动处理，降低低位分布不均的问题。
3. 通过数组长度计算桶索引。
4. 如果桶为空，直接放入节点。
5. 如果桶不为空，通过 equals() 判断 Key 是否相同。
6. 如果 Key 相同，更新 Value；否则处理哈希冲突。

常见索引计算方式：

```java
int index = (n - 1) & hash;
```

这里的 n 是数组长度。HashMap 通常使用 2 的幂作为数组容量，因此可以使用位运算代替取模运算。

### 2. 哈希冲突

不同 Key 可能计算出相同的数组索引，这种情况称为哈希冲突。

HashMap 使用链地址法解决冲突：

- 冲突较少时，同一个桶中的节点通过链表连接。
- 链表较长时，在满足容量等条件的情况下，可能转换为红黑树。
- 红黑树能够降低严重冲突时的查询复杂度。

常见实现中的树化阈值为 8，退化阈值为 6，最小树化容量为 64。这些属于具体实现参数，不应误认为 Map 接口的规范要求。

### 3. HashMap 扩容机制

HashMap 使用负载因子控制扩容。默认负载因子通常为 0.75。

当元素数量超过容量与负载因子的乘积时，会触发扩容。

例如，数组容量为 16，负载因子为 0.75，则阈值为 12。当元素数量超过阈值时，通常扩容为原来的两倍。

扩容需要重新分配桶位置。由于容量通常翻倍，节点的新位置只可能是原索引或原索引加旧容量，具体通过哈希值中的相应位判断。

扩容可能产生数组分配和节点迁移开销，因此对于数据量较大的场景，可以合理设置初始容量。

### 4. HashMap 常见面试陷阱

**问题一：为什么 HashMap 的 Key 要重写 equals 和 hashCode？**

因为 HashMap 先根据 hashCode 定位桶，再通过 equals 判断 Key 是否相同。

如果两个对象 equals 返回 true，那么必须保证 hashCode 相同。否则可能进入不同桶，导致逻辑上相同的 Key 无法正确覆盖。

**问题二：HashMap 为什么线程不安全？**

并发修改时，可能出现数据覆盖、更新丢失、读取不一致等问题。扩容和结构修改也不是线程安全操作。

**问题三：可变对象能否作为 HashMap 的 Key？**

不推荐。如果对象加入 Map 后，其参与 hashCode 或 equals 计算的字段发生变化，可能导致后续无法通过原对象正常查找或删除。

## 四、HashSet 原理

HashSet 基于 HashMap 实现，集合元素作为 HashMap 的 Key，Value 使用统一的占位对象。

```java
Set<String> set = new HashSet<>();

set.add("Java");
set.add("Spring");
set.add("Java");

System.out.println(set.size()); // 2
```

HashSet 不允许重复元素，判断重复主要依赖 hashCode 和 equals。

常见面试题：

- HashSet 是否有序？不保证顺序。
- HashSet 是否允许 null？允许一个 null。
- HashSet 如何去重？先通过哈希定位，再使用 equals 判断。
- LinkedHashSet 如何保证顺序？通过额外的链表维护插入顺序。

## 五、并发集合

### 1. ConcurrentHashMap

ConcurrentHashMap 是线程安全的 Map 实现，适用于多线程共享键值数据的场景。

早期实现采用分段锁思想，将整个 Map 划分为多个段，不同段可以并发操作。

常见现代实现采用数组、链表、红黑树以及 CAS 和 synchronized 等机制：

- 空桶插入可以尝试 CAS。
- 冲突桶的更新通常通过 synchronized 进行局部同步。
- 读取操作通常不需要对整个 Map 加锁。
- 扩容期间可以由多个线程协助迁移数据。

ConcurrentHashMap 不允许 null Key 和 null Value。这有助于避免并发读取时无法区分不存在的映射与映射值为 null 的情况。

```java
ConcurrentHashMap<String, Integer> map =
        new ConcurrentHashMap<>();

map.put("count", 1);
map.compute("count", (key, value) ->
        value == null ? 1 : value + 1);
```

注意：单次 put、get 等操作具有相应的并发保证，但多个独立操作组合起来不一定构成原子事务。需要复合更新时，应考虑 compute、merge 等原子操作。

### 2. CopyOnWriteArrayList

CopyOnWriteArrayList 使用写时复制机制。

读取时直接访问当前数组，不需要对读取操作加锁。写入时复制原数组，在新数组中完成修改，再发布新数组。

优点：

- 读操作并发性能较好。
- 迭代时不需要额外同步。
- 迭代器能够读取创建时的数组快照。

缺点：

- 写入需要复制数组，开销较大。
- 并发写入需要同步。
- 迭代器不反映创建之后的修改。
- 不适合频繁写入和超大集合。

```java
CopyOnWriteArrayList<String> list =
        new CopyOnWriteArrayList<>();

list.add("A");
list.add("B");

for (String value : list) {
    System.out.println(value);
}
```

适用于读多写少的配置列表、监听器列表等场景。

## 六、泛型与类型擦除

泛型允许在编译阶段指定集合元素类型，减少类型转换和运行时类型错误。

```java
List<String> names = new ArrayList<>();
names.add("Tom");

String name = names.get(0);
```

没有泛型时，集合通常需要将元素转换为 Object，取出后再强制类型转换，容易产生 ClassCastException。

### 1. 泛型上界与下界

上界使用 extends，表示泛型类型必须是指定类型或其子类型。

```java
public static double sum(
        List<? extends Number> numbers) {
    double result = 0;
    for (Number number : numbers) {
        result += number.doubleValue();
    }
    return result;
}
```

下界使用 super，表示泛型类型必须是指定类型或其父类型。

```java
public static void addNumbers(
        List<? super Integer> list) {
    list.add(10);
    list.add(20);
}
```

常见记忆方法：PECS，即 Producer Extends，Consumer Super。

- 主要从集合读取数据，使用 extends。
- 主要向集合写入数据，使用 super。
- 需要同时读写具体类型时，可以使用精确的泛型类型。

### 2. 类型擦除

Java 泛型主要通过类型擦除实现。编译器在编译阶段检查类型，生成字节码时会擦除大部分泛型类型信息，并在需要的位置插入类型转换。

例如，List<String> 和 List<Integer> 在运行时通常共享相同的原始类型 List。

类型擦除带来的限制：

- 不能直接 new T()。
- 不能直接创建泛型数组。
- 不能使用基本类型作为泛型参数。
- 不能通过运行时直接判断 List<String> 和 List<Integer> 的区别。
- 不能仅通过不同泛型参数重载方法。

泛型方法可以独立声明类型参数：

```java
public static <T> T first(List<T> list) {
    return list.isEmpty() ? null : list.get(0);
}
```

## 七、Fail-Fast 与 Fail-Safe

Fail-Fast 指快速失败机制。集合迭代过程中，如果检测到集合发生了不符合迭代器预期的结构性修改，可能抛出 ConcurrentModificationException。

ArrayList 的迭代器通过 modCount 和 expectedModCount 检测结构修改。

需要注意：

- Fail-Fast 不是线程安全机制。
- 它不能保证一定检测到所有并发修改。
- 它主要用于尽早发现错误，不应依赖异常控制业务流程。

Fail-Safe 是常见的描述性说法，并非 Java 集合框架统一规定的正式接口机制。

例如 CopyOnWriteArrayList 使用快照迭代器，迭代期间的修改不会影响当前迭代器读取的数组。

## 八、迭代器删除与常见陷阱

错误示例：

```java
List<Integer> list =
        new ArrayList<>(Arrays.asList(1, 2, 3));

for (Integer value : list) {
    if (value == 2) {
        list.remove(value);
    }
}
```

增强 for 循环底层使用迭代器。直接通过集合删除元素可能触发 ConcurrentModificationException。

正确方式：

```java
Iterator<Integer> iterator = list.iterator();

while (iterator.hasNext()) {
    Integer value = iterator.next();
    if (value == 2) {
        iterator.remove();
    }
}
```

也可以使用 removeIf：

```java
list.removeIf(value -> value == 2);
```

需要注意，Iterator.remove() 只能删除最近一次 next() 返回的元素，并且一次 next() 之后不能重复调用 remove()。

## 九、面试高频追问

1. HashMap 和 Hashtable 有什么区别？

   HashMap 不保证线程安全，允许 null Key 和 null Value；Hashtable 使用同步方法保证基本线程安全，不允许 null Key 和 null Value。并发业务通常优先考虑 ConcurrentHashMap。

2. 为什么 ArrayList 查询快？

   因为底层是数组，可以根据索引直接定位元素。

3. HashMap 的时间复杂度是多少？

   正常情况下查询和插入接近 O(1)，严重哈希冲突时链表查询可能达到 O(n)，树化后通常可以降低到 O(log n)。

4. ConcurrentHashMap 能否保证所有业务操作原子性？

   不能。单个原子方法有相应保证，跨多个操作的业务事务需要额外设计。

5. 为什么泛型不能使用基本类型？

   Java 泛型参数必须是引用类型，基本类型需要使用包装类，例如 Integer、Long。

6. 迭代器删除为什么安全？

   因为迭代器能够同步维护自身的预期修改计数和遍历状态。

---
