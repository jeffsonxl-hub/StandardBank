
| 接口           | 描述                                            |
| ------------ | --------------------------------------------- |
| Collection   | 集合框架中最基础的接口，一个collection存储一组无序，不唯一的对象，一般不直接使用 |
| List         | Collection的子接口，存储一组有序，不唯一的对象，开发中常用的接口之一       |
| Set          | Colectionde的子接口，存储一组无需，唯一的对象                  |
| SortedSet    | Set的子接口，可以对集合中的元素进行排序                         |
| Map          | 独立于Collection的另外一个接口，存储一组键值对象，提供键到值的映射        |
| SortedMap    | Map的子接口，可以对集合中的键值元素进行排序                       |
| Map.Entry    | Map的内部接口，描述Map中的一个键值对元素                       |
| Iterator     | 专用来输出集合元素的接口，一般适用于无序集合，从前向后单向输出元素             |
| Listiterator | Iterator的子接口，可以双向输出集合中的元素                     |
| Enumeration  | 传统输出接口，被Iterator取代                            |
| Queue        | 队列接口, 此接口的实现类可以实现队列操作                         |
## Collection 接口
- 集合框架中最基础的接口，一个collection存储一组无序，不唯一的对象，一般不直接使用
- 继承Iterable接口 专门用来迭代，把集合中的元素全部取出来
- Collection中的所有元素可以通过iterator进行迭代(List, Set)
- Collection常用方法

| 方法                                | 描述                    |
| --------------------------------- | --------------------- |
| int size()                        | 获取集合长度                |
| boolean isEmpty()                 | 判断集合是否为空              |
| boolean contains(Object o)        | 判断集合是否包含某个元素          |
| boolean containsAll(Collection c) | 判断集合中是否存在某个集合总所有元素    |
| Iterator<> iterator()             | 实例化Iterator接口，遍历集合    |
| Object[] toArray()                | 将集合转换成一个Object类型的对象数组 |
| boolean add(E e)                  | 向集合中添加元素              |
| bollean addAll(Collection c)      | 向集合中添加某个集合中的所有元素      |
| boolean remove(Object o)          | 从集合中移除元素              |
| boolean removeAll(Collection c)   | 从集合中移除满足条件的另一个集合      |
| void clear()                      | 清空集合                  |
| boolean equals(Collection c)      | 比较两个集合是否相等            |
| int hashCode()                    | 获取集合对象的哈希值            |

## Collection的子接口
- List：存放有序，不唯一的元素
- Set: 存放无序，唯一的元素
- Queue：队列接口
**List 接口**
- List接口继承Collection接口的基础上进行了扩展
常用扩展方法

| 方法                                         | 描述                                                   |
| ------------------------------------------ | ---------------------------------------------------- |
| E get(int index)                           | 通过下标获取集合中制定位置的元素                                     |
| E set(int index, E element)                | 替换集合中制定位置的元素                                         |
| void add(int index, E element)             | 向集合中指定位置添加元素                                         |
| E remove (int index)                       | 移除集合中指定位置的元素并返回该元素                                   |
| int indexOf(Object o)                      | 查找某个对象在集合中的位置下标                                      |
| int lastIndexOf (Object o)                 | 从后向前查找某个对象在集合中的下标, 结果跟indexOf相同. 如果确定对象位置靠后，适合这个方法查找 |
| ListIterator<> listiterator()              | 实例化ListIterator接口                                    |
| List<> sublist(int fromIndex, int toIndex) | 获取集合中的子集合，**取值左开右闭**                                 |
**List接口类的实现类**
- **ArrayList**
	- 优点：查找快，因为元素是连续的，可以快速求出下标从而取出元素
	- 缺点：增删慢，因为元素是连续的，添加一个元素，就必须先将后序的元素依次后移一位，在把新元素加入，删除反之同理
```java
while (iterator.hasNext()) {  
    String next = iterator.next();  
    System.out.println(next);  
}
```
- **linkedList**
	- 采用链表形式存储，跟ArrayList恰好相反
	- 优点：增减快
	- 缺点：查询慢
	- Methods：
		- list.offer(E e);  //same as list.add()
		- list.push(E e) // add at the first position, same as list.addFirst(E e)
		- list.peekFirst() // get the first element
		- list.peekLast() //get the last element
		- list.pollFirst() // get the first element and get it out of list as well.
		- list.pollLast() // get the last element and get it out of list as well.

**Set 接口**
- **HashSet** 存储一组无序且唯一的元素，这里的无序是指元素的存储和遍历的顺序不一致
```java
public static void main(String[] args) {  
    HashSet<String> set = new HashSet<String>();  
    set.add("a");  
    set.add("b");  
    set.add("c");  
    set.add("a"); //the element in set must be unique, so "a" wouldn't be added to set again.  
    System.out.println(set);  
    //get element from Set  
    for (String value : set) {  
        System.out.println(value);  
    }  
  
    //remove element  
    set.remove("a");  
    System.out.println(set);  
}
```
- **LinkedHashSet** 存储一组有序且唯一的元素，有序指存储跟遍历的顺序是一致
```java
//LinkedHashSet example, ordered and unique values  
LinkedHashSet<String> linkedSet = new LinkedHashSet<String>();  
linkedSet.add("A");  
linkedSet.add("B");  
linkedSet.add("C");  
linkedSet.add("D");  
Iterator<String> iterator = linkedSet.iterator();  
while (iterator.hasNext()) {  
    System.out.println(iterator.next());  
}

        //唯一性  
    LinkedHashSet<A>  linkedHashSet = new LinkedHashSet<A>();  
    linkedHashSet.add(new A(1));  
    linkedHashSet.add(new A(1));  
    System.out.println(linkedHashSet.size()); //size =1, only one A is added  

class A{  
    private int num;  
    public A(int number){  
        this.num = number;  
    }  
  
    @Override  
    public boolean equals(Object o) {  
        if (this == o) return true;  
        if (o == null || getClass() != o.getClass()) return false;  
        A a = (A) o;  
        return num == a.num;  
    }  
  
    @Override  
    public int hashCode() {  
        return Objects.hash(num);  
    }
```

- **TreeSet**  存储一组有序且唯一的数据，但这里的有序跟LinkedHashSet的有序不同，是指集合内部会自动给所有元素按照升序排序
```java
//TreeSet example  
TreeSet<Integer> treeSet = new TreeSet<Integer>();  
treeSet.add(1);  
treeSet.add(6);  
treeSet.add(4);  
treeSet.add(8);  
treeSet.add(9);  
treeSet.add(2);  
Iterator itr = treeSet.iterator();  
while (itr.hasNext()) {  
    System.out.println(itr.next());  
}  
//same as while loop.  
for (Integer integer : treeSet) {  
    System.out.println(integer);  
}
```
the output is 
1
2
4
6
8
9
```java
TreeSet<A> treeSet1 = new TreeSet<A>();  
treeSet1.add(new A(1));  
treeSet1.add(new A(6));  
treeSet1.add(new A(3));  
treeSet1.add(new A(5));  
for (A a : treeSet1) {  
    System.out.println(a);  
}

class A implements Comparable<A> {  
    private int num;  
    public A(int number){  
        this.num = number;  
    }  
  
    @Override  
    public boolean equals(Object o) {  
        if (this == o) return true;  
        if (o == null || getClass() != o.getClass()) return false;  
        A a = (A) o;  
        return num == a.num;  
    }  
  
    @Override  
    public int hashCode() {  
        return Objects.hash(num);  
    }  
  
    /**  
     * A大于B 返回值大于0  
     * A等于B 返回值等于0  
     * A小于B 返回值小于0  
     * @param o the object to be compared.  
     * @return  
     */  
    @Override  
    public int compareTo(A o) {  
        return this.num - o.num;  
    }  
  
    @Override  
    public String toString() {  
        String rt = "A { " +  num + " }";  
        return rt;  
    }  
}
```
The output is 
A { 1 }
A { 3 }
A { 5 }
A { 6 }
## Map 接口
Map接口是独立于Collection接口的另一个体系
区别在于Set，List，Collection只能操作单个元素，Map可以操作一对元素，Map中的元素是以Key-Value的形式进行存储的

| 方法                                  | 描述                      |
| ----------------------------------- | ----------------------- |
| int size()                          | 获取集合长度                  |
| boolean isEmpty()                   | 判读集合是否为空                |
| boolean containsKey(Object key)     | 判读是否存在key               |
| boolean containsValue(Object value) | 判断是否存在value             |
| V get(Object key)                   | 通过key取出对应的value         |
| V put(Object key,Object value)      | 向集合添加一对Key，value        |
| V remove(Object key)                | 通过key移除集合元素             |
| void clear()                        | 清空集合                    |
| Set keySet()                        | 取出所有的key，返回Set          |
| Collection values()                 | 取出所有的value，返回Collection |
| Set entrySet()                      | 将Map转换为Set对象            |
| int hashCode()                      | 获取集合的散列码                |
| boolean equals(Object o)            | 比较两个集合是否相等              |
- **HashMap**：存储一组无序，key不可重复，value可重复的元素
- **Hashtable**：存储一组无序，key不可重复，value可重复的元素
- **TreeMap**：存储一组有序，key不可重复， value可以重复的元素，可以按照key的值来排序
```java
public static void main(String[] args) {  
    //HashMap example  
    HashMap<String,String> map = new HashMap<>();  
    map.put("a", "a");  
    map.put("b", "b");  
    map.put("c", "c");  
    map.put("d", "d");  
    System.out.println(map);  
    map.put("c", "e");  
    System.out.println(map);  
    map.forEach((k,v)->{  
        System.out.println(k + ": " + v);  
    });  
  
    map.remove("a");  
    System.out.println(map);  
    //containsKey(Object), containsValue(Object)  
    boolean haskey = map.containsKey("a");  
    System.out.println(haskey);  
    boolean hasValue = map.containsValue("a");  
    System.out.println(hasValue);  
    //keySet()  
    Set keySet = map.keySet();  
    Iterator iterator = keySet.iterator();  
    while(iterator.hasNext()){  
        Object key = iterator.next();  
        Object value = map.get(key);  
        System.out.println(key + ": " + value);  
    }  
    //values()  
    Collection<String> values = map.values();  
    for (String v : values){  
        System.out.println(v);  
    }  
    //entrySet()  
    Set<Map.Entry<String,String>> entrySet = map.entrySet();  
    Iterator<Map.Entry<String,String>> iterator2 = entrySet.iterator();  
    while(iterator2.hasNext()){  
        System.out.println(iterator2.next());  
    }  
  
}
```
