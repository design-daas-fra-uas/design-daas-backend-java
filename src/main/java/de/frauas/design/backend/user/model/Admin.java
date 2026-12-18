package de.frauas.design.backend.user.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** An administrator account; enabled by default and not subject to email verification. */
@Entity
@DiscriminatorValue("admin")
public class Admin extends BaseUser {

    public Admin() {
    }

    @Override
    public String getRole() {
        return "admin";
    }

    @Override
    public String toString() {
        return "Admin(super=" + super.toString() + ")";
    }
}
