package ru.itmo.is.common.security;

import org.springframework.stereotype.Component;
import ru.itmo.is.catalog.domain.RentalSpot;
import ru.itmo.is.catalog.repository.RentalSpotRepository;
import ru.itmo.is.common.api.UserType;
import ru.itmo.is.employee.domain.Client;
import ru.itmo.is.employee.domain.Employee;
import ru.itmo.is.employee.repository.ClientRepository;
import ru.itmo.is.employee.repository.EmployeeRepository;

import java.util.Optional;

/** Проверка существования пользователя и lookup (PLAYBOOK §6.4, OI-5). */
@Component
public class UserDirectory {

    private final EmployeeRepository employeeRepository;
    private final ClientRepository clientRepository;
    private final RentalSpotRepository rentalSpotRepository;

    public UserDirectory(EmployeeRepository employeeRepository,
                         ClientRepository clientRepository,
                         RentalSpotRepository rentalSpotRepository) {
        this.employeeRepository = employeeRepository;
        this.clientRepository = clientRepository;
        this.rentalSpotRepository = rentalSpotRepository;
    }

    public boolean exists(UserType type, long id) {
        return switch (type) {
            case CLIENT -> clientRepository.existsById(id);
            case EMPLOYEE -> employeeRepository.existsById(id);
        };
    }

    public Optional<Employee> findEmployee(long id) {
        return employeeRepository.findById(id);
    }

    public Optional<Client> findClient(long id) {
        return clientRepository.findById(id);
    }

    public Optional<String> findSpotAddress(Long spotId) {
        if (spotId == null) {
            return Optional.empty();
        }
        return rentalSpotRepository.findById(spotId).map(RentalSpot::getAddress);
    }
}