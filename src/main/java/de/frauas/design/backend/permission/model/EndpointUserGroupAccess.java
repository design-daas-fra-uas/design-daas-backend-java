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
 * Permission rule granting or denying a user group access to one endpoint
 * (resolution step 2).
 */
@Entity
@Table(
        name = "endpoint_user_group_access",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_endpoint_user_group_access",
                columnNames = {"user_group_id", "endpoint_id"}))
public class EndpointUserGroupAccess {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_group_id", nullable = false)
    private Integer userGroupId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "endpoint_id", nullable = false)
    private Endpoint endpoint;

    @Column(name = "allow_access", nullable = false)
    private boolean allowAccess;

    public EndpointUserGroupAccess() {
    }

    public Integer getId() {
        return this.id;
    }

    public Integer getUserGroupId() {
        return this.userGroupId;
    }

    public Endpoint getEndpoint() {
        return this.endpoint;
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

    public void setEndpoint(Endpoint endpoint) {
        this.endpoint = endpoint;
    }

    public void setAllowAccess(boolean allowAccess) {
        this.allowAccess = allowAccess;
    }
}
