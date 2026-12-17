package com.bprr.casemanagement.cases.domain;

import com.bprr.casemanagement.shared.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.CascadeType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Version;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** A team of users that cases can be routed to. */
@Entity
@Table(name = "teams")
public class Team extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "team", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("username")
    private List<TeamMember> members = new ArrayList<>();

    @Version
    private long version;

    protected Team() {
        // for JPA
    }

    public Team(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public List<TeamMember> getMembers() {
        return List.copyOf(members);
    }

    public Optional<TeamMember> member(String username) {
        return members.stream().filter(m -> m.getUsername().equals(username)).findFirst();
    }

    /** Adds the user, or updates them if already a member. */
    public TeamMember putMember(String username, java.util.Set<String> skills, boolean available) {
        var member = member(username).orElseGet(() -> {
            var created = new TeamMember(this, username);
            members.add(created);
            return created;
        });
        member.setSkills(skills);
        member.setAvailable(available);
        return member;
    }

    public boolean removeMember(String username) {
        return members.removeIf(m -> m.getUsername().equals(username));
    }
}
