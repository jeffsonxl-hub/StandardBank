package com.kuiliu.springdemo.jpa.repository;

import com.kuiliu.springdemo.jpa.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface UsesRepository extends JpaRepository<User,Integer> {

    List<User> findByName(String name);

    boolean existsByName(String name);

    @Query("select u from User u where u.age >= :age")
    List<User> findAdults(@Param("age") Integer age);

    @Query(value="select * from users where age >= :age", nativeQuery = true)
    List<User> findAdultsNative(@Param("age") Integer age);
}
