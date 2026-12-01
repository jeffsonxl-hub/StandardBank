
A collection stores data. A stream describes **how to process a sequence of data**.

For example:

> Start with transactions → keep deposits → extract amounts → calculate the total.

For the examples below, assume we have a `Transaction` class with these methods:

```
String getAccountNumber()
String getType()
long getAmountInCents()
```

And this data:

|Account|Type|Amount in cents|
|---|---|---|
|ACC-001|DEPOSIT|10000|
|ACC-002|WITHDRAWAL|3000|
|ACC-001|DEPOSIT|5000|
|ACC-003|DEPOSIT|20000|

### Start with a regular loop

To find deposits of at least 10000 cents:

```java
List<Transaction> largeDeposits = new ArrayList<>();

for (Transaction transaction : transactions) {
    if ("DEPOSIT".equals(transaction.getType())
            && transaction.getAmountInCents() >= 10000) {
        largeDeposits.add(transaction);
    }
}
```

The stream version expresses the same processing steps:

```java
List<Transaction> largeDeposits = transactions.stream()
    .filter(transaction -> "DEPOSIT".equals(transaction.getType()))
    .filter(transaction -> transaction.getAmountInCents() >= 10000)
    .collect(Collectors.toList());
```

Read it from top to bottom:

1. Get a stream of transactions.
2. Keep deposits.
3. Keep amounts of at least 10000 cents.
4. Gather the results into a list.

Neither version is automatically better. Choose the one that makes the logic easiest to follow.

### The three parts of a stream pipeline

```
Source → intermediate operations → terminal operation
```

|Part|Purpose|Examples|
|---|---|---|
|Source|Supplies the elements|`transactions.stream()`|
|Intermediate operation|Describes a processing step|`filter`, `map`, `sorted`|
|Terminal operation|Requests a result or action|`collect`, `count`, `sum`, `forEach`|

### `filter`: keep matching elements

```java
List<Transaction> deposits = transactions.stream()
    .filter(transaction -> "DEPOSIT".equals(transaction.getType()))
    .collect(Collectors.toList());
```

The predicate returns `true` for elements we want to keep.

### `map`: transform each element

Get account numbers from transactions:

```java
List<String> accountNumbers = transactions.stream()
    .map(Transaction::getAccountNumber)
    .collect(Collectors.toList());
```

The stream changes from transactions to strings.

**Remember:** `filter` selects; `map` transforms.

### `distinct`: remove duplicates

```
List<String> uniqueAccounts = transactions.stream()
    .map(Transaction::getAccountNumber)
    .distinct()
    .collect(Collectors.toList());
```

Result:

```
ACC-001, ACC-002, ACC-003
```

For objects, correct duplicate detection depends on their equality rules. We’ll examine `equals()` and `hashCode()` with collection internals.

### `sorted`: arrange elements

```
List<Transaction> smallestFirst = transactions.stream()
    .sorted(Comparator.comparingLong(Transaction::getAmountInCents))
    .collect(Collectors.toList());
```

This sorts the results by amount. It does not rearrange the original list.

### `mapToLong` and `sum`: calculate a total

```
long totalDeposits = transactions.stream()
    .filter(transaction -> "DEPOSIT".equals(transaction.getType()))
    .mapToLong(Transaction::getAmountInCents)
    .sum();
```

Result: **35000 cents**.

`mapToLong` produces a stream of primitive `long` values, making numeric operations straightforward.

### `anyMatch`: ask whether at least one element matches

```
boolean hasLargeTransaction = transactions.stream()
    .anyMatch(transaction -> transaction.getAmountInCents() >= 20000);
```

Result: `true`.

It can stop once it finds a match.

### `findFirst`: get the first result, if one exists

```
Optional<Transaction> firstWithdrawal = transactions.stream()
    .filter(transaction -> "WITHDRAWAL".equals(transaction.getType()))
    .findFirst();
```

`Optional` represents **a value that might be absent**.

```
firstWithdrawal.ifPresent(transaction ->
    System.out.println(transaction.getAmountInCents())
);
```

Avoid calling `get()` without knowing that a value exists.

### `groupingBy`: organize elements into groups

Group transactions by account:

```
Map<String, List<Transaction>> transactionsByAccount =
    transactions.stream()
        .collect(Collectors.groupingBy(Transaction::getAccountNumber));
```

Conceptually, the result is:

```
ACC-001 → [10000 deposit, 5000 deposit]
ACC-002 → [3000 withdrawal]
ACC-003 → [20000 deposit]
```

This is useful when one key needs to point to several related items.

## 3. Stream rules and common mistakes

**Streams are lazy.** Intermediate operations describe work; processing starts when a terminal operation requests it.

```
Stream<Transaction> deposits = transactions.stream()
    .filter(transaction -> "DEPOSIT".equals(transaction.getType()));
```

At this point, the filter has not processed the transactions.

```
List<Transaction> result = deposits.collect(Collectors.toList());
```

Now the pipeline runs.

**A stream can be consumed only once.**

```
Stream<Transaction> stream = transactions.stream();

stream.forEach(System.out::println);
stream.count(); // IllegalStateException: already consumed
```

Create another stream from the collection when needed.

**Avoid changing shared state inside a pipeline.**

Prefer:

```
List<String> accounts = transactions.stream()
    .map(Transaction::getAccountNumber)
    .collect(Collectors.toList());
```

Over adding elements to an external list inside `forEach`. Returning the result directly makes the code easier to understand and avoids shared-mutation problems if parallel processing is introduced.

**Parallel streams are not automatically faster.** They add coordination overhead and require suitable work. Start with ordinary streams.

**Checkpoint:** Does `filter()` change the original list?

No. It selects elements for the stream’s result. However, those elements can still be references to the same mutable objects.