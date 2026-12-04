package com.smartlogistics.network;

import com.smartlogistics.network.dto.CreateLocationRequest;
import com.smartlogistics.network.dto.LocationResponse;
import com.smartlogistics.network.entity.Location;
import com.smartlogistics.network.exception.DuplicateLocationCodeException;
import com.smartlogistics.network.exception.LocationNotFoundException;
import com.smartlogistics.network.repository.LocationRepository;
import com.smartlogistics.network.service.LocationService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.BeforeEach;

import java.util.Optional;

import static org.mockito.Mockito.*;

class LocationServiceTest {

    private LocationRepository repository;
    private LocationService service;

    @BeforeEach
    void setUp() {
        repository = mock(LocationRepository.class);
        service = new LocationService(repository);
    }

    @Test
    void shouldFindLocationById() {
        // Arrange
        Location location = new Location("BG", "Beograd", true);

        when(repository.findById(1L))
                .thenReturn(Optional.of(location));

        // Act
        LocationResponse response = service.findById(1L);

        // Assert
        assertEquals("BG", response.code());
        assertEquals("Beograd", response.name());
        assertTrue(response.active());
    }

    @Test
    void shouldThrowExceptionWhenLocationNotFound() {
        // Arrange
        when(repository.findById(99L))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                LocationNotFoundException.class,
                () -> service.findById(99L)
        );
    }

    @Test
    void shouldRejectDuplicateLocationCode() {
        CreateLocationRequest request =
                new CreateLocationRequest("BG", "Beograd");

        when(repository.existsByCode("BG"))
                .thenReturn(true);

        assertThrows(
                DuplicateLocationCodeException.class,
                () -> service.create(request)
        );

        verify(repository, never()).save(any(Location.class));
    }
}