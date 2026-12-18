package de.frauas.design.backend.desktop.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.List;

/**
 * A single virtual desktop, optionally organised into one or more {@link DesktopGroup}s.
 */
@Entity
@Table(name = "desktops")
public class Desktop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column
    private String description;

    /** Inverse side of DesktopGroup.desktops — allows DesktopDto to include group IDs. */
    @ManyToMany(mappedBy = "desktops", fetch = FetchType.LAZY)
    private List<DesktopGroup> desktopGroups = new ArrayList<>();

    public Desktop() {
    }

    public Integer getId() {
        return this.id;
    }

    public String getDescription() {
        return this.description;
    }

    public List<DesktopGroup> getDesktopGroups() {
        return this.desktopGroups;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setDesktopGroups(List<DesktopGroup> desktopGroups) {
        this.desktopGroups = desktopGroups;
    }

    @Override
    public String toString() {
        return "Desktop(id=" + this.getId() + ", description=" + this.getDescription() + ")";
    }
}
