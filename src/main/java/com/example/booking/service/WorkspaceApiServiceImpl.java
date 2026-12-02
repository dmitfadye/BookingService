package com.example.booking.service;

import com.example.booking.dto.WorkspaceRequest;
import com.example.booking.dto.WorkspaceResponse;
import com.example.booking.model.CoworkingDesk;
import com.example.booking.model.MeetingRoom;
import com.example.booking.model.Workspace;
import com.example.booking.model.WorkspaceType;
import com.example.booking.repository.WorkspaceJpaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Реализация каталога рабочих пространств на Spring Data JPA.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WorkspaceApiServiceImpl implements WorkspaceApiService {

    private final WorkspaceJpaRepository workspaceJpaRepository;

    @Override
    public List<WorkspaceResponse> findAll(WorkspaceType type, Boolean active) {
        log.debug("Поиск пространств: type={}, active={}", type, active);
        List<Workspace> workspaces;
        if (active != null) {
            workspaces = workspaceJpaRepository.findByActive(active);
        } else {
            workspaces = workspaceJpaRepository.findAll();
        }
        List<WorkspaceResponse> result = workspaces.stream()
                .filter(workspace -> type == null || workspace.getType() == type)
                .map(this::toResponse)
                .toList();
        log.debug("Найдено пространств после фильтрации: {}", result.size());
        return result;
    }

    @Override
    public WorkspaceResponse findById(Long id) {
        WorkspaceResponse response = toResponse(getWorkspace(id));
        log.debug("Пространство #{} найдено", id);
        return response;
    }

    @Override
    @Transactional
    public WorkspaceResponse create(WorkspaceRequest request) {
        log.info("Создание пространства: name={}, type={}", request.name(), request.type());
        Workspace workspace = buildWorkspace(null, request, true);
        WorkspaceResponse response = toResponse(workspaceJpaRepository.save(workspace));
        log.info("Пространство #{} создано: name={}", response.id(), response.name());
        return response;
    }

    @Override
    @Transactional
    public WorkspaceResponse update(Long id, WorkspaceRequest request) {
        log.info("Обновление пространства #{}: name={}", id, request.name());
        Workspace existing = getWorkspace(id);
        if (request.type() != existing.getType()) {
            log.warn("Обновление пространства #{} отклонено: попытка сменить тип", id);
            throw new IllegalArgumentException("Нельзя изменить тип пространства");
        }
        Workspace updated = buildWorkspace(id, request, existing.isActive());
        WorkspaceResponse response = toResponse(workspaceJpaRepository.save(updated));
        log.info("Пространство #{} обновлено", id);
        return response;
    }

    @Override
    @Transactional
    public void delete(Long id) {
        log.info("Удаление пространства #{}", id);
        workspaceJpaRepository.delete(getWorkspace(id));
        log.info("Пространство #{} удалено", id);
    }

    private Workspace getWorkspace(Long id) {
        return workspaceJpaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Пространство не найдено: " + id));
    }

    private Workspace buildWorkspace(Long id, WorkspaceRequest request, boolean active) {
        switch (request.type()) {
            case MEETING_ROOM:
                return new MeetingRoom(id, request.name(), request.location(),
                        request.capacity(), request.pricePerHour(), active,
                        request.projector() != null && request.projector(),
                        request.videoConference() != null && request.videoConference());
            case COWORKING_DESK:
                return new CoworkingDesk(id, request.name(), request.location(),
                        request.capacity(), request.pricePerHour(), active,
                        request.monitorIncluded() != null && request.monitorIncluded(),
                        request.nearWindow() != null && request.nearWindow());
            default:
                throw new IllegalArgumentException("Неизвестный тип пространства: " + request.type());
        }
    }

    private WorkspaceResponse toResponse(Workspace workspace) {
        Boolean projector = null;
        Boolean videoConference = null;
        Boolean monitorIncluded = null;
        Boolean nearWindow = null;
        if (workspace instanceof MeetingRoom) {
            MeetingRoom room = (MeetingRoom) workspace;
            projector = room.isProjector();
            videoConference = room.isVideoConference();
        } else if (workspace instanceof CoworkingDesk) {
            CoworkingDesk desk = (CoworkingDesk) workspace;
            monitorIncluded = desk.isMonitorIncluded();
            nearWindow = desk.isNearWindow();
        }
        return new WorkspaceResponse(
                workspace.getId(),
                workspace.getName(),
                workspace.getLocation(),
                workspace.getCapacity(),
                workspace.getPricePerHour(),
                workspace.getType(),
                workspace.isActive(),
                projector,
                videoConference,
                monitorIncluded,
                nearWindow
        );
    }
}
