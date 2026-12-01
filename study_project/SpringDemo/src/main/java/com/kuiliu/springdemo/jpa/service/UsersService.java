package com.kuiliu.springdemo.jpa.service;

import com.kuiliu.springdemo.jpa.entity.User;
import com.kuiliu.springdemo.jpa.repository.UsesRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Transactional
public class UsersService {

    private final UsesRepository usesRepository;
    public UsersService(UsesRepository usesRepository) {
        this.usesRepository = usesRepository;
    }

    public List<User> findAll() {
        List<User> users = usesRepository.findAll();
        return users;
    }
    public User findById(Integer id) {
        return usesRepository.findById(id)
                .orElseThrow(()-> new IllegalArgumentException("User not found"));

    }

    public void save(User user) {
        usesRepository.save(user);
    }

    public void delete(Integer id) {
        usesRepository.deleteById(id);
    }

    public void update(User user) {
        usesRepository.save(user);
    }

    public List<User> findByUsername(String username) {
        return usesRepository.findByName(username);
    }

    public List<User> findAudit(int age){
        return usesRepository.findAdults(18);
    }
}
