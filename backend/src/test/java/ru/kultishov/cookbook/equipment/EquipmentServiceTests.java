package ru.kultishov.cookbook.equipment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import ru.kultishov.cookbook.equipment.dto.EquipmentRequest;
import ru.kultishov.cookbook.equipment.dto.EquipmentResponse;
import ru.kultishov.cookbook.equipment.exception.EquipmentAlreadyExistsException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EquipmentServiceTests {
    @Mock
    private EquipmentRepository repository;

    @InjectMocks
    private EquipmentService service;

    @Test
    void savesNormalizedEquipmentAndReturnsItsId() {
        EquipmentRequest request = new EquipmentRequest("  Сковорода  ");
        Equipment saved = mock(Equipment.class);
        when(saved.getId()).thenReturn(15);
        when(saved.getName()).thenReturn("СКОВОРОДА");
        when(repository.save(any(Equipment.class))).thenReturn(saved);

        EquipmentResponse response = service.create(request);

        verify(repository).existsByName("СКОВОРОДА");
        verify(repository).save(argThat(equipment -> "СКОВОРОДА".equals(equipment.getName())));
        assertEquals(new EquipmentResponse(15, "СКОВОРОДА"), response);
    }

    @Test
    void rejectsDuplicateWithoutSaving() {
        EquipmentRequest request = new EquipmentRequest("  сКоВоРоДа  ");
        when(repository.existsByName("СКОВОРОДА")).thenReturn(true);

        assertThrows(EquipmentAlreadyExistsException.class, () -> service.create(request));
        verify(repository, never()).save(any(Equipment.class));
    }

    @Test
    void requestsEquipmentSortedByNameAndMapsResponse() {
        Equipment equipment = mock(Equipment.class);
        when(equipment.getId()).thenReturn(15);
        when(equipment.getName()).thenReturn("СКОВОРОДА");
        when(repository.findAll(Sort.by("name"))).thenReturn(List.of(equipment));

        assertEquals(List.of(new EquipmentResponse(15, "СКОВОРОДА")), service.findAll());
    }
}
