package com.miempresa.miapp.controller;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.miempresa.miapp.model.Client;
import com.miempresa.miapp.model.Courier;
import com.miempresa.miapp.model.Route;
import com.miempresa.miapp.model.User;
import com.miempresa.miapp.repository.ClientRepository;
import com.miempresa.miapp.repository.CourierRepository;
import com.miempresa.miapp.repository.RouteRepository;
import com.miempresa.miapp.repository.UserRepository;

@Controller
@RequestMapping("/delivery")
public class RouteController {

        @Autowired
        private UserRepository userRepository;

        @Autowired
        private RouteRepository routeRepository;

        @Autowired
        private CourierRepository courierRepository;

        @Autowired
        private ClientRepository clientRepository;

        @GetMapping("/courier/{id}/orders")
        public String courierOrders(@PathVariable Long id, Model model) {

                // Obtener usuario autenticado
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                String username = auth.getName();

                User user = userRepository.findByUsername(username)
                                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));

                // Buscar mensajero
                Courier courier = courierRepository.findById(id)
                                .orElseThrow(() -> new RuntimeException("Mensajero no encontrado"));

                // Validar que pertenezca al usuario autenticado
                if (!courier.getUserId().getId().equals(user.getId())) {
                        throw new RuntimeException("No tienes permiso para consultar este mensajero");
                }

                // Obtener únicamente sus pedidos asignados para entrega
                List<Route> routes = routeRepository.findByDeliveryCourier(
                                String.valueOf(courier.getId()));

                model.addAttribute("courier", courier);
                model.addAttribute("routes", routes);

                return "pages/delivery-table";
        }

        @GetMapping("/route/form/{id_courier}/{id_user}")
        public String delivery_form(@PathVariable Long id_courier,
                        @PathVariable Long id_user,
                        Model model) {

                User user = userRepository.findById(id_user)
                                .orElseThrow(() -> new RuntimeException("User not found"));

                Courier courier = courierRepository.findById(id_courier)
                                .orElseThrow(() -> new RuntimeException("Courier not found"));

                Route route = new Route();
                route.setDeliveryCourier(String.valueOf(courier.getId()));

                model.addAttribute("route", route);
                model.addAttribute("clients", clientRepository.findByUserId(user));

                return "pages/delivery-form";
        }

        @PutMapping("/route/save")
        public String updateRoute(@RequestParam List<String> orders,
                        @RequestParam("deliveryCourier") String courier) {

                // Obtener usuario autenticado
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                String username = auth.getName();

                User user = userRepository.findByUsername(username)
                                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));

                // Validar mensajero de entrega
                Long courierId = Long.parseLong(courier);

                Courier deliveryCourier = courierRepository.findById(courierId)
                                .orElseThrow(() -> new RuntimeException("Mensajero no encontrado"));

                if (!deliveryCourier.getUserId().getId().equals(user.getId())) {
                        throw new RuntimeException("El mensajero no pertenece al usuario");
                }

                int deliveryRouteId = (int) (System.currentTimeMillis() / 1000);

                for (String code : orders) {

                        Client client = clientRepository.findById(code)
                                        .orElseThrow(() -> new RuntimeException(
                                                        "Cliente no encontrado: " + code));

                        // Validar que el pedido pertenezca al usuario
                        if (!client.getUserId().getId().equals(user.getId())) {
                                throw new RuntimeException("El pedido no pertenece al usuario: " + code);
                        }

                        // Buscar todas las rutas asociadas al pedido
                        List<Route> existingRoutes = routeRepository.findAllByClient(client);

                        Route route;

                        if (existingRoutes.isEmpty()) {

                                // Si no existe una ruta, crearla
                                route = new Route();
                                route.setClient(client);
                                route.setClientName(client.getName());
                                route.setAddress(client.getAddress());
                                route.setCreatedAt(LocalDateTime.now());
                                route.setUserId(user);
                                route.setDelivered(false);

                        } else {

                                // Buscar una ruta perteneciente al usuario
                                route = existingRoutes.stream()
                                                .filter(r -> r.getUserId() != null
                                                                && r.getUserId().getId().equals(user.getId()))
                                                .filter(r -> r.getDeliveryCourier() == null
                                                                || r.getDeliveryCourier().isEmpty())
                                                .findFirst()
                                                .orElseGet(() -> existingRoutes.stream()
                                                                .filter(r -> r.getUserId() != null
                                                                                && r.getUserId().getId()
                                                                                                .equals(user.getId()))
                                                                .findFirst()
                                                                .orElseThrow(() -> new RuntimeException(
                                                                                "No se encontró una ruta del usuario para el pedido: "
                                                                                                + code)));
                        }

                        // Actualizar únicamente los campos de entrega
                        route.setDelivered(true);
                        route.setDeliveryCourier(courier);
                        route.setDeliveryRoute(deliveryRouteId);

                        routeRepository.save(route);
                }

                return "redirect:/delivery/courier/" + courier + "/orders";
        }

}
