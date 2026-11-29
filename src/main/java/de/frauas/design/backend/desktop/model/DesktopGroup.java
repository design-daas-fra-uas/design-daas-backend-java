package de.frauas.design.backend.desktop.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.List;

/**
 * A named group of {@link Desktop}s. Access is granted collectively by associating a
 * {@link de.frauas.design.backend.user.model.UserGroup} with a {@code DesktopGroup}.
 */
@Entity
@Table(name = "desktop_groups")
public class DesktopGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, unique = true)
    private String description;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "desktops_to_desktop_groups",
            joinColumns = @JoinColumn(name = "desktop_group_id"),
            inverseJoinColumns = @JoinColumn(name = "desktop_id"))
    private List<Desktop> desktops = new ArrayList<>();

    @ManyToMany(mappedBy = "desktopGroups", fetch = FetchType.LAZY)
    private List<de.frauas.design.backend.user.model.UserGroup> userGroups = new ArrayList<>();

    public DesktopGroup() {
    }

    public Integer getId() {
        return this.id;
    }

    public String getDescription() {
        return this.description;
    }

    public List<Desktop> getDesktops() {
        return this.desktops;
    }

    public List<de.frauas.design.backend.user.model.UserGroup> getUserGroups() {
        return this.userGroups;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setDesktops(List<Desktop> desktops) {
        this.desktops = desktops;
    }

    public void setUserGroups(List<de.frauas.design.backend.user.model.UserGroup> userGroups) {
        this.userGroups = userGroups;
    }

    @Override
    public String toString() {
        return "DesktopGroup(id=" + this.getId() + ", description=" + this.getDescription() + ")";
    }

    @Override
    public boolean equals(final Object o) {
        if (o == this) return true;
        if (!(o instanceof DesktopGroup)) return false;
        final DesktopGroup other = (DesktopGroup) o;
        if (!other.canEqual((Object) this)) return false;
        final Object this$id = this.getId();
        final Object other$id = other.getId();
        if (this$id == null ? other$id != null : !this$id.equals(other$id)) return false;
        return true;
    }

    protected boolean canEqual(final Object other) {
        return other instanceof DesktopGroup;
    }

    @Override
    public int hashCode() {
        final int PRIME = 59;
        int result = 1;
        final Object $id = this.getId();
        result = result * PRIME + ($id == null ? 43 : $id.hashCode());
        return result;
    }
}
