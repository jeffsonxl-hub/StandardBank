https://www.youtube.com/watch?v=tj5sLSFjVj4
A good Youtube video to catch up with Lambdas expression

就是函数接口

## Lambda expressions（Lambda 表达式）

A lambda is **a short way to provide a piece of behavior**.

Imagine you want to tell Java:

> “For each transaction, print its description.”

You can write that behavior directly:

```
description -> System.out.println(description)
```

The arrow separates the input from the action:

```
input -> action
```

Here are three common shapes:

```
() -> System.out.println("Completed")     // No input
amount -> amount > 1000                   // One input
(first, second) -> first + second         // Two inputs
```

A lambda that needs several statements uses braces:

```
amount -> {
    long fee = 100;
    return amount + fee;
}
```

### Where can Java use a lambda?

A lambda needs a target type called a **functional interface（函数式接口）**: an interface with exactly one abstract method.

```
@FunctionalInterface
interface TransactionRule {
    boolean matches(long amountInCents);
}
```

We can supply the method’s behavior using a lambda:

```
TransactionRule largeTransaction = amount -> amount >= 10000;

System.out.println(largeTransaction.matches(15000)); // true
System.out.println(largeTransaction.matches(5000));  // false
```

Think of the interface as a question:

> “Does this amount match the rule?”

The lambda supplies the rule.

### Four interfaces you’ll frequently see

Java already provides common functional interfaces in `java.util.function`.

| Interface        | What it does                             | Example                       |
| ---------------- | ---------------------------------------- | ----------------------------- |
| `Predicate<T>`   | Tests a value and returns `boolean`      | Is this transaction large?    |
| `Function<T, R>` | Converts a value into another value      | Transaction → account number  |
| `Consumer<T>`    | Uses a value without returning a result  | Print a transaction           |
| `Supplier<T>`    | Produces a value without receiving input | Create a new transaction list |
|                  |                                          |                               |

```
Predicate<Long> isLarge = amount -> amount >= 10000;

Function<String, String> normalize = text -> text.trim();

Consumer<String> print = text -> System.out.println(text);

Supplier<List<String>> createList = () -> new ArrayList<>();
```

### Method references（方法引用）

When a lambda simply calls an existing method, you can often shorten it:

```
Consumer<String> print = System.out::println;
```

This is equivalent here to:

```
Consumer<String> print = text -> System.out.println(text);
```

`::` means “use this method as the behavior.”

### A common restriction

A lambda can read a local variable from the surrounding method only if that variable is **final or effectively final**.

“Effectively final” means you assign it once and do not reassign it.

```
long threshold = 10000;
Predicate<Long> isLarge = amount -> amount >= threshold;
```

If you later reassign `threshold` in that method, this lambda will no longer compile.

This restriction applies to the captured variable. It does **not** make objects referenced by that variable immutable.

**Checkpoint:** Which functional interface would you use to check whether an account is active?

`Predicate<Account>`, because the result is true or false.
