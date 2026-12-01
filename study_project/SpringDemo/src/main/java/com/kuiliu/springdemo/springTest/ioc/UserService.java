package com.kuiliu.springdemo.springTest.ioc;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class UserService {
    private final UserRepository userRepository;

    @Autowired
    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void save() {
        this.userRepository.save();
        this.userRepository.printAddress();
    }

}
