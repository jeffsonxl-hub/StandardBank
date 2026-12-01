

Generics let you write reusable code while telling Java **which types are allowed**.

```
List<String> accountNumbers = new ArrayList<>();
accountNumbers.add("ACC-001");
```

`List<String>` means “a list of strings.”

This is rejected by the compiler:

```
accountNumbers.add(123);
```

That is useful: Java catches the mistake before the program runs.

### A generic class

```
class Box<T> {
    private final T value;

    Box(T value) {
        this.value = value;
    }

    public T getValue() {
        return value;
    }
}
```

`T` is a placeholder for a type.

```
Box<String> accountNumber = new Box<>("ACC-001");
Box<Long> balance = new Box<>(5000L);
```

The same class can safely hold different kinds of values.

Generic type arguments must be reference types, so use `Long`, not `long`.

### One important rule

Even though `Integer` is a kind of `Number`, this is invalid:

```
List<Number> numbers = new ArrayList<Integer>();
```

Why? If Java allowed it, we could add a `Double` through `numbers`, breaking the original list’s promise to contain integers.

A wildcard can express a more flexible relationship:

```
public double total(List<? extends Number> numbers) {
    double result = 0;

    for (Number number : numbers) {
        result += number.doubleValue();
    }

    return result;
}
```

This accepts lists of `Integer`, `Long`, or other `Number` subtypes.

For now, remember:

- `<? extends Number>`: safely read values as `Number`; you generally cannot add values.
- `<? super Integer>`: safely add `Integer` values; reading gives you `Object`.

### Type erasure（类型擦除）

Java checks most generic rules during compilation. At runtime, an ordinary generic object generally does not retain its specific type argument.

For example, `new ArrayList<String>()` does not carry a runtime rule that checks every insertion is a string. The compiler normally provides that protection.

**Checkpoint:** What is the main benefit of `List<String>` over a raw `List`?

It catches type mistakes at compile time and avoids unnecessary casts.


----------------------------------------------------------------------------
The easiest way to remember this is:

- `extends` → mainly **read**
- `super` → mainly **write**

### 1. `<? extends Number>` — read numbers

```
List<Integer> integers = List.of(10, 20, 30);
List<? extends Number> numbers = integers;

Number value = numbers.get(0); // Safe: Integer is a Number
System.out.println(value);     // 10
```

You cannot normally add anything:

```
numbers.add(40);    // Compile error
numbers.add(3.14);  // Compile error
```

Why? Java only knows that `numbers` is a list of **some unknown subtype of `Number`**.

It could be:

```
List<Integer>
List<Double>
List<Long>
```

If it is really a `List<Integer>`, adding `3.14` would be unsafe. Because Java does not know the exact subtype, it prevents additions.

A useful example:

```
static double sum(List<? extends Number> numbers) {
    double total = 0;

    for (Number number : numbers) {
        total += number.doubleValue();
    }

    return total;
}
```

This accepts different number lists:

```
sum(List.of(1, 2, 3));       // List<Integer>
sum(List.of(1.5, 2.5));      // List<Double>
```

### 2. `<? super Integer>` — add integers

```
List<Number> numbers = new ArrayList<>();
List<? super Integer> destination = numbers;

destination.add(10); // Safe
destination.add(20); // Safe
```

Why is adding `Integer` safe?

The real list can only be one of these compatible types:

```
List<Integer>
List<Number>
List<Object>
```

All three can safely store an `Integer`.

However, when reading:

```
Object value = destination.get(0); // Safe
```

This is not allowed:

```
Integer value = destination.get(0); // Compile error
```

Java only knows that the list accepts integers. The real list could be a `List<Number>` containing both `Integer` and `Double`, so Java can only guarantee that a retrieved value is an `Object`.

A useful example:

```
static void addNumbers(List<? super Integer> destination) {
    destination.add(10);
    destination.add(20);
}
```

It works with:

```
List<Integer> integers = new ArrayList<>();
List<Number> numbers = new ArrayList<>();
List<Object> objects = new ArrayList<>();

addNumbers(integers);
addNumbers(numbers);
addNumbers(objects);
```

Remember **PECS**:

- **Producer Extends**: if a collection gives values to you, use `extends`.
- **Consumer Super**: if a collection receives values from you, use `super`.