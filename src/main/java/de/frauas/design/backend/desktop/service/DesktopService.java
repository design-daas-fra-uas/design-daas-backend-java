package de.frauas.design.backend.desktop.service;

import de.frauas.design.backend.desktop.dto.DesktopCreateRequest;
import de.frauas.design.backend.desktop.dto.DesktopDto;
import de.frauas.design.backend.desktop.dto.DesktopGroupCreateRequest;
import de.frauas.design.backend.desktop.dto.DesktopGroupDto;
import de.frauas.design.backend.desktop.exception.DesktopGroupAlreadyExistsException;
import de.frauas.design.backend.desktop.exception.DesktopGroupNotFoundException;
import de.frauas.design.backend.desktop.exception.DesktopNotFoundException;
import de.frauas.design.backend.desktop.exception.UserGroupAlreadyAssociatedException;
import de.frauas.design.backend.desktop.model.Desktop;
import de.frauas.design.backend.desktop.model.DesktopGroup;
import de.frauas.design.backend.desktop.repository.DesktopGroupRepository;
import de.frauas.design.backend.desktop.repository.DesktopRepository;
import de.frauas.design.backend.user.exception.UserGroupNotFoundException;
import de.frauas.design.backend.user.model.UserGroup;
import de.frauas.design.backend.user.repository.UserGroupRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Core business logic for desktop and desktop-group management, including user-group
 * association handling.
 */
@Service
public class DesktopService {
    private static final Logger log = LoggerFactory.getLogger(DesktopService.class);

    private final DesktopRepository desktopRepository;
    private final DesktopGroupRepository desktopGroupRepository;
    private final UserGroupRepository userGroupRepository;

    public DesktopService(
            DesktopRepository desktopRepository,
            DesktopGroupRepository desktopGroupRepository,
            UserGroupRepository userGroupRepository) {
        this.desktopRepository = desktopRepository;
        this.desktopGroupRepository = desktopGroupRepository;
        this.userGroupRepository = userGroupRepository;
    }

    // ---- Desktops ----

    /**
     * Returns every desktop.
     *
     * @return all desktops
     */
    @Transactional(readOnly = true)
    public List<DesktopDto> getAllDesktops() {
        log.debug("getAllDesktops");
        return desktopRepository.findAll().stream().map(DesktopDto::from).toList();
    }

    /**
     * Looks up a single desktop by ID.
     *
     * @param id the desktop ID
     * @return the matching desktop
     * @throws DesktopNotFoundException if no desktop exists with the given id
     */
    @Transactional(readOnly = true)
    public DesktopDto getDesktopById(Integer id) {
        log.debug("getDesktopById — id={}", id);
        return DesktopDto.from(findDesktopById(id));
    }

    /**
     * Creates a new desktop, optionally cascade-creating desktop subgroups for it.
     *
     * @param request the desktop to create, plus any subgroups to create alongside it
     * @throws DesktopGroupAlreadyExistsException if a subgroup description is already taken
     */
    @Transactional
    public void createDesktop(DesktopCreateRequest request) {
        log.debug("createDesktop(DesktopCreateRequest) — description={}", request.description());
        List<DesktopCreateRequest.SubGroupRequest> subGroups =
                request.groups() != null ? request.groups() : List.of();
        assertSubGroupDescriptionsAvailable(subGroups);
        List<DesktopGroup> existingGroups = loadExistingGroups(request.existingGroupIds());

        Desktop desktop = new Desktop();
        desktop.setDescription(request.description());
        Desktop savedDesktop = desktopRepository.save(desktop);
        for (DesktopGroup group : existingGroups) {
            linkDesktopAndGroup(savedDesktop, group);
            desktopGroupRepository.save(group);
        }
        for (DesktopCreateRequest.SubGroupRequest sgReq : subGroups) {
            DesktopGroup g = new DesktopGroup();
            g.setDescription(sgReq.description());
            linkDesktopAndGroup(savedDesktop, g);
            desktopGroupRepository.save(g);
            log.debug(
                    "createDesktop — created sub-group description={} for desktopId={}",
                    g.getDescription(),
                    savedDesktop.getId());
        }
        log.info(
                "createDesktop — desktop created id={} newGroups={} existingGroups={}",
                savedDesktop.getId(),
                subGroups.size(),
                existingGroups.size());
    }

    /**
     * Loads the desktop groups a new desktop is to join, before anything is saved.
     *
     * @throws DesktopGroupNotFoundException naming the first id that does not exist
     */
    private List<DesktopGroup> loadExistingGroups(List<Integer> ids) {
        if (ids == null) {
            return List.of();
        }
        List<DesktopGroup> groups = new ArrayList<>();
        for (Integer id : new LinkedHashSet<>(ids)) {
            groups.add(desktopGroupRepository.findById(id).orElseThrow(() -> new DesktopGroupNotFoundException(id)));
        }
        return groups;
    }

    /**
     * Rejects the request if two subgroups share a description or a description is already taken.
     *
     * @throws DesktopGroupAlreadyExistsException naming the first conflicting description
     */
    private void assertSubGroupDescriptionsAvailable(List<DesktopCreateRequest.SubGroupRequest> subGroups) {
        Set<String> seen = new HashSet<>();
        for (DesktopCreateRequest.SubGroupRequest sgReq : subGroups) {
            String description = sgReq.description();
            if (!seen.add(description) || desktopGroupRepository.existsByDescription(description)) {
                throw new DesktopGroupAlreadyExistsException(description);
            }
        }
    }

    /**
     * Permanently deletes a desktop. It is removed from every desktop group first, because
     * {@link DesktopGroup} owns that join table; the groups themselves are kept.
     *
     * @param id the ID of the desktop to delete
     * @throws DesktopNotFoundException if no desktop exists with the given id
     */
    @Transactional
    public void deleteDesktop(Integer id) {
        log.debug("deleteDesktop — id={}", id);
        Desktop desktop = findDesktopById(id);
        List<DesktopGroup> groups = new ArrayList<>(desktop.getDesktopGroups());
        groups.forEach(g -> g.getDesktops().remove(desktop));
        desktopGroupRepository.saveAll(groups);
        desktop.getDesktopGroups().clear();
        desktopRepository.delete(desktop);
        log.info("deleteDesktop — desktop deleted id={} formerGroups={}", id, groups.size());
    }

    // ---- DesktopGroups ----

    /**
     * Returns every desktop group.
     *
     * @return all desktop groups
     */
    @Transactional(readOnly = true)
    public List<DesktopGroupDto> getAllDesktopGroups() {
        log.debug("getAllDesktopGroups");
        return desktopGroupRepository.findAll().stream()
                .map(DesktopGroupDto::from)
                .toList();
    }

    /**
     * Creates a new desktop group.
     *
     * @param request the group data
     * @throws DesktopGroupAlreadyExistsException if a group with the same description exists
     */
    @Transactional
    public void createDesktopGroup(DesktopGroupCreateRequest request) {
        log.debug("createDesktopGroup — description={}", request.description());
        if (desktopGroupRepository.existsByDescription(request.description())) {
            log.warn("createDesktopGroup — description={} already exists", request.description());
            throw new DesktopGroupAlreadyExistsException(request.description());
        }
        DesktopGroup g = new DesktopGroup();
        g.setDescription(request.description());
        DesktopGroup savedGroup = desktopGroupRepository.save(g);
        log.info("createDesktopGroup — created id={}", savedGroup.getId());
    }

    /**
     * Permanently deletes a desktop group. It is unlinked from every user group first, because
     * {@link UserGroup} owns that join table. Its desktop links (owned by the group) are removed
     * by Hibernate; the desktops and user groups themselves are kept.
     *
     * @param id the ID of the desktop group to delete
     * @throws DesktopGroupNotFoundException if no desktop group exists with the given id
     */
    @Transactional
    public void deleteDesktopGroup(Integer id) {
        log.debug("deleteDesktopGroup — id={}", id);
        DesktopGroup group = findDesktopGroupById(id);
        List<UserGroup> userGroups = new ArrayList<>(group.getUserGroups());
        userGroups.forEach(ug -> ug.getDesktopGroups().remove(group));
        userGroupRepository.saveAll(userGroups);
        group.getUserGroups().clear();
        desktopGroupRepository.delete(group);
        log.info("deleteDesktopGroup — desktop group deleted id={} formerUserGroups={}", id, userGroups.size());
    }

    /**
     * Associates a {@code UserGroup} with a {@code DesktopGroup}, granting that user group's
     * members access to every desktop in the desktop group.
     *
     * @param desktopGroupId the ID of the desktop group to associate
     * @param userGroupId the ID of the user group to associate
     * @throws DesktopGroupNotFoundException if no desktop group exists with the given id
     * @throws UserGroupNotFoundException if no user group exists with the given id
     * @throws UserGroupAlreadyAssociatedException if the user group is already associated
     *     with the desktop group
     */
    @Transactional
    public void addUserGroupToDesktopGroup(Integer desktopGroupId, Integer userGroupId) {
        log.debug("addUserGroupToDesktopGroup — desktopGroupId={} userGroupId={}", desktopGroupId, userGroupId);
        DesktopGroup dg = findDesktopGroupById(desktopGroupId);
        UserGroup ug = findUserGroupById(userGroupId);
        if (ug.getDesktopGroups().contains(dg)) {
            log.warn(
                    "addUserGroupToDesktopGroup — desktopGroupId={} userGroupId={} already associated",
                    desktopGroupId,
                    userGroupId);
            throw new UserGroupAlreadyAssociatedException(desktopGroupId, userGroupId);
        }
        linkUserGroupAndDesktopGroup(ug, dg);
        userGroupRepository.save(ug);
        log.info(
                "addUserGroupToDesktopGroup — desktopGroupId={} userGroupId={} association created",
                desktopGroupId,
                userGroupId);
    }

    private Desktop findDesktopById(Integer id) {
        return desktopRepository.findById(id).orElseThrow(() -> {
            log.warn("getDesktopById — desktopId={} not found", id);
            return new DesktopNotFoundException(id);
        });
    }

    private DesktopGroup findDesktopGroupById(Integer id) {
        return desktopGroupRepository.findById(id).orElseThrow(() -> {
            log.warn("addUserGroupToDesktopGroup — desktopGroupId={} not found", id);
            return new DesktopGroupNotFoundException(id);
        });
    }

    private UserGroup findUserGroupById(Integer id) {
        return userGroupRepository.findById(id).orElseThrow(() -> {
            log.warn("addUserGroupToDesktopGroup — userGroupId={} not found", id);
            return new UserGroupNotFoundException(id);
        });
    }

    private void linkDesktopAndGroup(Desktop desktop, DesktopGroup group) {
        if (!group.getDesktops().contains(desktop)) {
            group.getDesktops().add(desktop);
        }
        if (!desktop.getDesktopGroups().contains(group)) {
            desktop.getDesktopGroups().add(group);
        }
    }

    private void linkUserGroupAndDesktopGroup(UserGroup userGroup, DesktopGroup desktopGroup) {
        if (!userGroup.getDesktopGroups().contains(desktopGroup)) {
            userGroup.getDesktopGroups().add(desktopGroup);
        }
        if (!desktopGroup.getUserGroups().contains(userGroup)) {
            desktopGroup.getUserGroups().add(userGroup);
        }
    }
}
