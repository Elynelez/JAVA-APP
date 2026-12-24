package com.miempresa.miapp.controller;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.miempresa.miapp.model.Client;
import com.miempresa.miapp.model.Customer;
import com.miempresa.miapp.model.User;
import com.miempresa.miapp.repository.ClientRepository;
import com.miempresa.miapp.repository.CustomerRepository;
import com.miempresa.miapp.repository.UserRepository;
import com.miempresa.miapp.model.Route;
import com.miempresa.miapp.repository.RouteRepository;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.io.ByteArrayOutputStream;

@Controller
public class ClientController {

        @Autowired
        private RouteRepository routeRepository;

        @Autowired
        private ClientRepository clientRepository;

        @Autowired
        private CustomerRepository customerRepository;

        @Autowired
        private UserRepository userRepository;

        public byte[] generateQRCodeImage(String text, int width, int height) throws WriterException, IOException {
                BitMatrix bitMatrix = new MultiFormatWriter().encode(text, BarcodeFormat.QR_CODE, width, height);
                ByteArrayOutputStream pngOutputStream = new ByteArrayOutputStream();
                MatrixToImageWriter.writeToStream(bitMatrix, "PNG", pngOutputStream);
                return pngOutputStream.toByteArray();
        }

        @GetMapping("/delivery/client/form/{id_customer}/{id_user}")
        public String client_form_with_id(@PathVariable Long id_customer,
                        @PathVariable Long id_user,
                        Model model) {

                Customer customer = customerRepository.findById(id_customer)
                                .orElseThrow(() -> new RuntimeException("Cliente no encontrado: " + id_customer));

                User user = userRepository.findById(id_user)
                                .orElseThrow(() -> new RuntimeException("Usuario no encontrado: " + id_user));

                Client client = new Client();
                client.setUserId(user);
                client.setCustomerId(customer);

                model.addAttribute("client", client);
                return "pages/client-form";
        }

        @PostMapping("/client/save")
        public String saveClient(@ModelAttribute Client client) {

                client.setId(client.getId().toUpperCase());

                // 1. Guardar el pedido
                Client savedClient = clientRepository.save(client);

                // 2. Crear su registro de ruta
                Route route = new Route();

                route.setUserId(savedClient.getUserId());
                route.setClient(savedClient);
                route.setClientName(savedClient.getName());
                route.setAddress(savedClient.getAddress());
                route.setDelivered(false);

                // 3. Guardar el registro de ruta
                routeRepository.save(route);

                return "redirect:/client/download-qr?id=" + savedClient.getId();
        }

        @GetMapping("/client/exists")
        @ResponseBody
        public boolean clientExists(@RequestParam String id) {

                Authentication auth = SecurityContextHolder.getContext()
                                .getAuthentication();

                String username = auth.getName();

                User user = userRepository.findByUsername(username)
                                .orElseThrow(() -> new RuntimeException(
                                                "Usuario no encontrado: " + username));

                return clientRepository.existsByIdAndUserId(
                                id.trim().toUpperCase(),
                                user);
        }

        @PostMapping("/customer/save")
        public String saveCustomer(@ModelAttribute Customer customer, Model model, HttpServletRequest request) {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                String username = auth.getName();

                User user = userRepository.findByUsername(username)
                                .orElseThrow(() -> new RuntimeException("Usuario no encontrado: " + username));

                customer.setUserId(user);
                customerRepository.save(customer);

                String baseUrl = request.getScheme() + "://" + request.getServerName() +
                                (request.getServerPort() != 80 && request.getServerPort() != 443
                                                ? ":" + request.getServerPort()
                                                : "");

                String link = baseUrl + "/delivery/client/form/" + customer.getId() + "/"
                                + customer.getUserId().getId();

                model.addAttribute("message", "Pásale el siguiente link a tu cliente:");
                model.addAttribute("link", link);
                model.addAttribute("customer", new Customer());

                return "pages/customer-form";
        }

        @GetMapping("/client/download-qr")
        public ResponseEntity<byte[]> downloadQr(@RequestParam String id) throws WriterException, IOException {
                Client client = clientRepository.findById(id)
                                .orElseThrow(() -> new RuntimeException("Cliente no encontrado: " + id));

                // Construir el contenido JSON manualmente
                String qrContent = "{"
                                + "\"id\":\"" + client.getId() + "\","
                                + "\"name\":\"" + client.getName() + "\","
                                + "\"cedula\":\"" + client.getCedula() + "\","
                                + "\"address\":\"" + client.getAddress() + "\","
                                + "\"city\":\"" + client.getCity() + "\","
                                + "\"department\":\"" + client.getDepartment() + "\","
                                + "\"phone\":\"" + client.getPhone() + "\","
                                + "\"montoTotal\":\"" + client.getMontoTotal() + "\""
                                + "}";

                byte[] qrImage = generateQRCodeImage(qrContent, 300, 300);

                ContentDisposition contentDisposition = ContentDisposition.builder("attachment")
                                .filename("orden_" + client.getId() + ".png")
                                .build();

                return ResponseEntity.status(HttpStatus.OK)
                                .header("Content-Type", "image/png")
                                .header("Content-Disposition", contentDisposition.toString())
                                .body(qrImage);
        }

        @GetMapping("/check-client/{id}")
        public ResponseEntity<Boolean> checkClient(@PathVariable String id) {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                String username = auth.getName();

                User usuario = userRepository.findByUsername(username)
                                .orElseThrow(() -> new RuntimeException("Usuario no encontrado: " + username));

                boolean exists = clientRepository.existsByIdAndUserId(id, usuario);

                return ResponseEntity.ok(exists);
        }

        @GetMapping("/delivery/client/table")
        public String client_table(Model model) {
                List<Client> clients = clientRepository.findAll();
                model.addAttribute("clients", clients);
                return "pages/client-table";
        }

        @GetMapping("/delivery/customer/form")
        public String customer_form(Model model) {
                model.addAttribute("customer", new Customer());
                return "pages/customer-form";
        }

        @GetMapping("/delivery/customer/table")
        public String listCustomers(Model model, HttpServletRequest request) {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                String username = auth.getName();

                User user = userRepository.findByUsername(username)
                                .orElseThrow(() -> new RuntimeException("Usuario no encontrado: " + username));

                List<Customer> customers = customerRepository.findByUserId(user);

                String baseUrl = request.getScheme() + "://" + request.getServerName() +
                                (request.getServerPort() != 80 && request.getServerPort() != 443
                                                ? ":" + request.getServerPort()
                                                : "");

                for (Customer customer : customers) {
                        String link = baseUrl + "/delivery/client/form/" + customer.getId() + "/"
                                        + customer.getUserId().getId();
                        customer.setLink(link);
                }

                model.addAttribute("user", user);
                model.addAttribute("customers", customers);

                return "pages/customer-table";
        }

        @PutMapping("/delivery/customer/edit/{id}")
        public String updateCustomer(@PathVariable Long id, @ModelAttribute Customer updatedCustomer) {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                String username = auth.getName();

                User user = userRepository.findByUsername(username)
                                .orElseThrow(() -> new RuntimeException("Usuario no encontrado: " + username));

                Customer existingCustomer = customerRepository.findById(id)
                                .orElseThrow(() -> new RuntimeException("Mensajero no encontrado con ID: " + id));

                // Verificar que el mensajero pertenece al usuario autenticado
                if (!existingCustomer.getUserId().getId().equals(user.getId())) {
                        throw new RuntimeException("No tienes permiso para editar este mensajero");
                }

                // Actualizar campos
                existingCustomer.setName(updatedCustomer.getName());
                existingCustomer.setActive(updatedCustomer.getActive());

                customerRepository.save(existingCustomer);

                return "redirect:/delivery/customer/table?updated=true";
        }

        @DeleteMapping("/delivery/customer/delete/{id}")
        public String deleteCustomer(@PathVariable Long id) {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                String username = auth.getName();

                User user = userRepository.findByUsername(username)
                                .orElseThrow(() -> new RuntimeException("Usuario no encontrado: " + username));

                Customer customer = customerRepository.findById(id)
                                .orElseThrow(() -> new RuntimeException("Mensajero no encontrado con ID: " + id));

                // Verificar que el mensajero pertenece al usuario autenticado
                if (!customer.getUserId().getId().equals(user.getId())) {
                        throw new RuntimeException("No tienes permiso para eliminar este mensajero");
                }

                customerRepository.delete(customer);

                return "redirect:/delivery/customer/table?deleted=true";
        }

}
