Java 的异常继承体系，可以理解成一棵树：**越往下，描述的问题越具体。**

```
Throwable                       所有异常和错误的父类
├── Error                       严重的系统或运行环境问题
│   ├── OutOfMemoryError
│   └── StackOverflowError
│
└── Exception                   程序可能需要处理的问题
    ├── IOException             Checked Exception
    │   └── FileNotFoundException
    ├── SQLException            Checked Exception
    │
    └── RuntimeException        Unchecked Exception
        ├── NullPointerException
        ├── IllegalArgumentException
        ├── IndexOutOfBoundsException
        └── IllegalStateException
```

**1. 三类的使用区别**

|类型|含义|编译器是否要求处理|常见做法|
|---|---|---|---|
|`Error`|严重问题，例如内存不足|不要求|普通业务代码通常不捕获|
|Checked Exception（受检异常）|需要调用者明确面对的失败，例如文件读取失败|**必须捕获，或用 `throws` 声明**|恢复、提示或继续向上传递|
|`RuntimeException`（运行时异常）|常用于参数错误、状态错误、编程错误|不要求|检查参数、修正逻辑；必要时在合适的边界捕获|

注意：**`RuntimeException` 也是 `Exception` 的子类。**  
`Exception` 中除 `RuntimeException` 及其子类之外的异常，都是受检异常。`Error` 及其子类也属于非受检异常。

**2. 继承决定 `catch` 能捕获谁**

父类类型的 `catch` 可以捕获它的子类：

```
try {
    throw new FileNotFoundException("文件不存在");
} catch (IOException exception) {
    System.out.println("文件读取失败");
}
```

因为：

```
FileNotFoundException → IOException → Exception
```

如果写多个 `catch`，**子类放前面，父类放后面**：

```
try {
    readFile();
} catch (FileNotFoundException exception) {
    System.out.println("找不到文件");
} catch (IOException exception) {
    System.out.println("其他读写问题");
}
```

反过来会编译失败，因为父类已经把子类异常捕获了。

一次异常只会进入**第一个匹配的 `catch`**。

另外：

- `catch (Exception exception)` 能捕获受检异常和运行时异常，但不能捕获 `Error`。
- `catch (Throwable throwable)` 连 `Error` 也能捕获，通常不适合普通业务处理。

**3. `throw` 和 `throws` 的区别**

```
void readFile() throws IOException {
    throw new IOException("读取失败");
}
```

|写法|意思|
|---|---|
|`throw new IOException(...)`|现在抛出一个异常对象|
|`throws IOException`|声明这个方法可能把该异常传给调用者|

`throws` **不是处理异常**，只是把处理责任交给调用者。

**4. 自定义异常：继承谁？**

继承 `Exception`，就创建了受检异常：

```
class ReportReadException extends Exception {
    ReportReadException(String message) {
        super(message);
    }
}
```

调用可能抛出它的方法时，必须捕获或声明。

继承 `RuntimeException`，就创建了非受检异常：

```
class InsufficientBalanceException extends RuntimeException {
    InsufficientBalanceException(String message) {
        super(message);
    }
}
```

调用者可以捕获，但编译器不强制要求。

选择时考虑：**是否希望调用者必须明确处理这类失败。** 业务异常可以采用任一种方式，要结合接口设计和项目规范。

**5. 方法重写时，异常也有继承规则**

假设父类方法声明：

```
void read() throws IOException
```

子类重写时可以：

- 声明相同异常：`IOException`。
- 声明更具体的异常：`FileNotFoundException`。
- 不声明异常。
- **不能扩大为 `throws Exception`**，也不能新增不相关的受检异常。

原因是：调用者按父类的约定，只准备处理 `IOException`，子类不能突然要求它处理更多受检异常。

这个限制不适用于新增 `RuntimeException`。

记住这三条就能抓住重点：**受检异常必须捕获或声明；父类 `catch` 能接住子类；重写方法不能扩大受检异常范围。**

20:41