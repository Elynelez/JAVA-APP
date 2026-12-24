
package com.miempresa.miapp.controller;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.miempresa.miapp.model.User;
import com.miempresa.miapp.model.Customer;
import com.miempresa.miapp.repository.UserRepository;
import com.miempresa.miapp.repository.CustomerRepository;

@Controller
@RequestMapping("/register")
public class RegisterController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @GetMapping
    public String registerForm() {
        return "pages/register";
    }

    @PostMapping
    @Transactional
    public String processRegister(
            @RequestParam String username,
            @RequestParam String email,
            @RequestParam String password) {

        // Verificar si el usuario ya existe
        if (userRepository.findByUsername(username).isPresent()) {
            return "redirect:/register?error=usuario_existente";
        }

        // Crear usuario
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setCreationDate(LocalDateTime.now());
        user.setRol("USUARIO");
        user.setStatus(true);

        // Guardar usuario
        User savedUser = userRepository.save(user);

        // Crear cliente Genérico
        Customer customer = new Customer();
        customer.setName("Genérico");
        customer.setActive(true);
        customer.setUserId(savedUser);

        // Guardar cliente asociado al usuario
        customerRepository.save(customer);

        return "redirect:/login?registered=true";
    }
}
