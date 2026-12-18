package de.frauas.design.backend.permission.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Permission rule granting or denying a user group access to every endpoint
 * inside an {@link EndpointGroup} (resolution step 4, least specific).
 */
@Entity
@Table(
        name = "endpoint_group_user_group_access",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_endpoint_group_user_group_access",
                columnNames = {"user_group_id", "endpoint_group_id"}))
public class EndpointGroupUserGroupAccess {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_group_id", nullable = false)
    private Integer userGroupId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "endpoint_group_id", nullable = false)
    private EndpointGroup endpointGroup;

    @Column(name = "allow_access", nullable = false)
    private boolean allowAccess;

    public EndpointGroupUserGroupAccess() {
    }

    public Integer getId() {
        return this.id;
    }

    public Integer getUserGroupId() {
        return this.userGroupId;
    }

    public EndpointGroup getEndpointGroup() {
        return this.endpointGroup;
    }

    public boolean isAllowAccess() {
        return this.allowAccess;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public void setUserGroupId(Integer userGroupId) {
        this.userGroupId = userGroupId;
    }

    public void setEndpointGroup(EndpointGroup endpointGroup) {
        this.endpointGroup = endpointGroup;
    }

    public void setAllowAccess(boolean allowAccess) {
        this.allowAccess = allowAccess;
    }
}
