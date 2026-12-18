package ru.kultishov.cookbook.equipment;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.kultishov.cookbook.equipment.dto.EquipmentRequest;
import ru.kultishov.cookbook.equipment.dto.EquipmentResponse;
import ru.kultishov.cookbook.equipment.exception.EquipmentAlreadyExistsException;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class EquipmentService {
    private final EquipmentRepository equipmentRepository;

    public EquipmentService(EquipmentRepository equipmentRepository) {
        this.equipmentRepository = equipmentRepository;
    }

    @Transactional
    public EquipmentResponse create(EquipmentRequest request) {
        String name = request.name();
        if (equipmentRepository.existsByName(name)) {
            throw new EquipmentAlreadyExistsException(name);
        }
        Equipment equipment = equipmentRepository.save(new Equipment(name));
        return EquipmentResponse.from(equipment);
    }

    public List<EquipmentResponse> findAll() {
        return equipmentRepository.findAll(Sort.by("name")).stream()
                .map(EquipmentResponse::from)
                .toList();
    }

    @Transactional
    public void delete(int id) {
        equipmentRepository.deleteEntryById(id);
    }
}
