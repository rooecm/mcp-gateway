# 阿里巴巴 Java 开发规约（P3C）

生成或修改 Java 代码时，必须遵守以下规约条目。

---

## 一、命名规范

1. 类名使用 UpperCamelCase：`UserService`、`OrderDTO`。
2. 方法名、参数名、变量名使用 lowerCamelCase：`getUserById`、`localValue`。
3. 常量全大写，下划线分隔：`MAX_RETRY_COUNT`。
4. 包名全小写，点分隔符之间仅一个自然语义的英语单词。
5. 抽象类以 `Abstract` 或 `Base` 开头；异常类以 `Exception` 结尾；测试类以被测类名 + `Test` 结尾。
6. POJO 中布尔类型变量不要加 `is` 前缀（避免框架序列化问题）。
7. 接口类中的方法和属性不要加任何修饰符号（public 也不要加）。
8. 枚举类名以 `Enum` 结尾，成员名全大写下划线分隔。
9. Service/DAO 层命名约定：
   - 获取单个对象：`getXxx`
   - 获取多个对象：`listXxx`
   - 获取统计值：`countXxx`
   - 插入：`saveXxx` / `insertXxx`
   - 删除：`removeXxx` / `deleteXxx`
   - 修改：`updateXxx`

---

## 二、OOP 规约

1. 避免通过对象引用访问静态变量或方法，直接用类名访问。
2. 所有覆写方法必须加 `@Override` 注解。
3. 可变参数（varargs）只能放在参数列表最后，尽量不用。
4. 外部正在调用的接口方法，不允许随意修改方法签名，避免对调用方产生影响。接口过时必须加 `@Deprecated` 注解，并说明新接口或新服务是什么。
5. Object 的 `equals` 方法容易抛 NPE，应使用常量或确定非 null 的对象来调用：`"test".equals(obj)`。
6. 所有整型包装类对象之间值的比较使用 `equals` 方法。
7. 浮点数之间等值判断使用 `BigDecimal`，禁止用 `==` 或 `equals` 比较浮点数。
8. POJO 类属性必须使用包装数据类型（`Integer` 而非 `int`）。
9. RPC 方法的返回值和参数必须使用包装数据类型。
10. 定义 DO/DTO/VO 等 POJO 类时不要设定默认值。
11. 构造方法中禁止加入任何业务逻辑，如需初始化用 `init` 方法。
12. 类内方法定义顺序：公有方法 > 保护方法 > 私有方法（被调用方法紧跟调用方法之后）。

---

## 三、集合处理

1. 使用集合转数组时使用 `toArray(T[] array)`，传入类型一致长度为 0 的空数组。
2. 使用工具类 `Arrays.asList()` 转换时，不要使用其修改方法（add/remove/clear）。
3. 不要在 foreach 循环里进行元素的 remove/add 操作，remove 请使用 Iterator。
4. 集合初始化时指定集合初始值大小：`new HashMap<>(expectedSize / 0.75 + 1)`。
5. 使用 `entrySet` 遍历 Map，而非 `keySet`。
6. Map 的 key/value 能否为 null 需注意：`HashMap` 允许，`ConcurrentHashMap` 不允许。
7. 合理利用好集合的有序性和稳定性，避免集合的无序性和不稳定性。
8. 使用 `Collections.emptyList()`/`emptyMap()` 返回空集合，而非 null。

---

## 四、并发处理

1. 获取单例对象需保证线程安全，其中的方法也要保证线程安全。
2. 创建线程或线程池时请指定有意义的线程名称，方便出错时回溯：`new ThreadFactory("mcp-tool-exec-%d")`。
3. 线程资源必须通过线程池提供，不允许自行显式创建线程。
4. 线程池不允许使用 `Executors` 创建，需通过 `ThreadPoolExecutor` 显式指定参数。
5. `SimpleDateFormat` 是线程不安全的，不要定义为 static 变量；推荐使用 `DateTimeFormatter`。
6. 高并发时同步调用应考虑锁的性能损耗，能用无锁数据结构（`ConcurrentHashMap`、`AtomicLong`）就不要用锁。
7. 对多个资源/锁加锁时，要保持一致的加锁顺序，防止死锁。
8. 并发修改同一记录时，加锁要加在应用层（乐观锁/悲观锁/分布式锁）。
9. 多线程并行处理定时任务时，使用 `ScheduledExecutorService` 而非 `Timer`。
10. `volatile` 解决多线程内存不可见问题，不能解决原子性问题（count++ 场景需用 AtomicInteger）。
11. `HashMap` 在容量不够 resize 时可能导致死链和 CPU 飙升，多线程场景使用 `ConcurrentHashMap`。

---

## 五、异常处理

1. 不要捕获 `RuntimeException`，应该用 `if` 预检查（如 NPE 用 null 判断代替 catch）。
2. 异常捕获后必须处理，不允许空 catch 块；不要用 `e.printStackTrace()`。
3. 不要在 finally 块中使用 return。
4. 捕获异常与抛出异常必须完全匹配，或捕获异常是抛出异常的父类。
5. 在调用 RPC、二方包或动态生成类的方法时，必须捕获 `Throwable` 来拦截。
6. 方法的返回值可以为 null，但必须注释说明什么情况下会返回 null。
7. 防止 NPE 是调用者的责任：调用远程服务、从数据库获取、集合元素取出时都要做 null 检查。
8. 定义时区分 unchecked / checked 异常：对于可恢复条件使用 checked，对于编程错误使用 unchecked。
9. 避免出现重复的代码（Don't Repeat Yourself），将公共方法/常量/模板抽取。

---

## 六、日志规范

1. 使用 SLF4J 门面（`LoggerFactory.getLogger(Xxx.class)`），不要直接使用 Log4j/Logback 的 API。
2. 日志文件至少保存 15 天。
3. 对 DEBUG/INFO 级别日志，用占位符方式输出：`log.info("userId: {}", userId)`。
4. 避免重复打印日志：设置 `additivity=false`。
5. 异常信息要包含两类信息：案发现场信息 + 异常堆栈：`log.error("操作失败, userId: {}", userId, e)`。
6. 生产环境禁止使用 `System.out` 或 `System.err`。
7. 日志级别使用规范：
   - `ERROR`：系统故障，需要人工介入
   - `WARN`：可恢复的问题，需关注
   - `INFO`：业务流程关键节点
   - `DEBUG`：开发调试信息，生产不开启

---

## 七、注释规约

1. 类、类属性、类方法必须用 Javadoc 规范（`/** */`），不要用 `//` 替代。
2. 所有抽象方法（接口方法）必须用 Javadoc 注释：返回值、参数、异常说明。
3. 方法内部单行注释在被注释语句上方另起一行，使用 `//`。
4. 所有枚举类型字段必须要有注释，说明每个数据项的用途。
5. 及时更新注释，避免注释与代码不一致。
6. 对于已无用的代码（方法、变量、类、配置文件、动态配置属性等）必须进行删除。
7. 好的命名、代码结构是自解释的，注释用于解释"为什么"而非"做了什么"。

---

## 八、控制语句

1. switch 中每个 case 要么 break/return 要么注释说明继续执行到哪个 case。
2. switch 必须包含 default 分支。
3. if/else/for/while/do 必须使用大括号，即使只有一行。
4. 三目运算符注意 NPE：`condition ? 包装类型 : 基本类型` 可能触发自动拆箱。
5. 超过三层嵌套的 if-else 请使用卫语句、策略模式、状态模式重构。
6. 避免取反逻辑运算符，例如用 `if (x < 628)` 代替 `if (!(x >= 628))`。

---

## 九、其他

1. 在使用正则表达式时，利用正则表达式的预编译功能（`Pattern.compile` 定义为常量）。
2. 字符串拼接使用 `StringBuilder` 的 append 方法（循环内）。
3. final 可以声明类、成员变量、方法、以及本地变量，适当使用 final（不允许被继承的类、不允许被覆写的方法、不允许被修改的变量）。
4. 慎用 Object 的 clone 方法来拷贝对象（默认浅拷贝）。
5. 类内方法定义的顺序依次是：公有方法或保护方法 > 私有方法 > getter/setter 方法。
6. 循环体内，字符串的连接方式使用 StringBuilder 的 append 方法进行扩展。
7. 不要使用 `new Date()` 后再 `SimpleDateFormat`，推荐 `java.time` 包下的 `LocalDateTime`、`Instant` 等。
