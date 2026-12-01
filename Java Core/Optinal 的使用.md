`Optional<T>` represents a value that **may be present or absent**. It is mainly useful as a method return type, replacing some `null` checks.

For example:

```java
public Optional<User> findUserById(Long id) {
    User user = userRepository.findById(id);
    return Optional.ofNullable(user);
}
```

The caller must then handle the “user not found” case explicitly.

### 1. Creating an Optional

```java
// Value must not be null
Optional<String> value = Optional.of("Hello");

// Value may be null
Optional<String> value = Optional.ofNullable(possiblyNull);

// Definitely empty
Optional<String> value = Optional.empty();
```

`Optional.of(null)` throws `NullPointerException`, while `ofNullable(null)` returns an empty `Optional`.

### 2. Providing a default value

```java
String name = optionalName.orElse("Unknown");
```

If creating the default value is expensive(too many steps), use `orElseGet()`:

```java
User user = optionalUser.orElseGet(() -> createDefaultUser());
```

The difference is:

```
optional.orElse(createDefaultUser());
```

`createDefaultUser()` is called even when the Optional contains a value.

```
optional.orElseGet(() -> createDefaultUser());
```

`createDefaultUser()` is called only when the Optional is empty.

### 3. Throwing an exception when empty

```
User user = optionalUser.orElseThrow(
        () -> new IllegalArgumentException("User not found")
);
```

**This is common in service code:

```java
public User getUser(Long id) {
    return userRepository.findById(id)
            .orElseThrow(() ->
                    new UserNotFoundException(id));
}
```

### 4. Performing an action when a value exists

```java
optionalUser.ifPresent(user ->
        System.out.println(user.getName())
);
```

Java 9 and later also supports both cases:

```
optionalUser.ifPresentOrElse(
        user -> System.out.println(user.getName()),
        () -> System.out.println("User not found")
);
```

### 5. Transforming the value with `map()`

Suppose you want the user’s name:

```java
Optional<String> name = optionalUser
        .map(User::getName);
```

If the user exists, `getName()` is called. If the user does not exist, the result remains empty.

You can combine it with a default:

```java
String name = optionalUser
        .map(User::getName)
        .orElse("Unknown");
```

This replaces code such as:

```java
String name;

if (user != null && user.getName() != null) {
    name = user.getName();
} else {
    name = "Unknown";
}
```

### 6. Filtering a value

```java
Optional<User> adultUser = optionalUser
        .filter(user -> user.getAge() >= 18);
```

The result is empty when:

- the original Optional is empty, or
- the user’s age is below 18.

A complete example:

```java
String email = optionalUser
        .filter(user -> user.getAge() >= 18)
        .map(User::getEmail)
        .orElse("No available email");
```

### 7. Using `flatMap()`

Use `flatMap()` when the mapping method already returns an `Optional`.

```java
public Optional<Address> findAddress(User user) {
    // ...
}
```

Correct:

```java
Optional<Address> address = optionalUser
        .flatMap(this::findAddress);
```

Using `map()` here would create a nested type:

```java
Optional<Optional<Address>>
```

The difference is:

|Method|Mapping function returns|Result|
|---|---|---|
|`map()`|`R`|`Optional<R>`|
|`flatMap()`|`Optional<R>`|`Optional<R>`|

### 8. Avoid calling `get()` directly

This compiles:

```java
User user = optionalUser.get();
```

But it throws `NoSuchElementException` when empty.

This style is also unnecessarily verbose:

```java
if (optionalUser.isPresent()) {
    User user = optionalUser.get();
}
```

Prefer:

```java
optionalUser.ifPresent(...);
```

or:

```java
User user = optionalUser.orElseThrow(...);
```

or transform it with:

```java
optionalUser.map(...).orElse(...);
```

### 9. Recommended usage

`Optional` is most useful as a return type:

```java
Optional<User> findUserById(Long id);
```

Usually avoid using it for entity fields or method parameters:

```java
// Usually avoid
private Optional<String> name;

public void updateUser(Optional<String> name) {
}
```

Use normal fields and parameters, with validation where needed.

Also return an empty collection when a method produces multiple values:

```java
// Preferred
List<User> findUsers(); // returns an empty list

// Usually unnecessary
Optional<List<User>> findUsers();
```

The most useful pattern to remember is:

```java
return findSomething()
        .filter(...)
        .map(...)
        .orElseThrow(...);
```

It handles missing values while keeping the normal processing steps clear.