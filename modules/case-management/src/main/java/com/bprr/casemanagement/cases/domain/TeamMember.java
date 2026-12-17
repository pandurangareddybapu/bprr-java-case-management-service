package com.bprr.casemanagement.cases.domain;

import com.bprr.casemanagement.shared.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.util.Set;
import java.util.TreeSet;

/** A user's membership of a team, with their skills and whether they can take new cases. */
@Entity
@Table(name = "team_members")
public class TeamMember extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false, updatable = false)
    private Team team;

    @Column(nullable = false, length = 100, updatable = false)
    private String username;

    @Column(nullable = false)
    private boolean available = true;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "team_member_skills", joinColumns = @JoinColumn(name = "member_id"))
    @Column(name = "skill", length = 50)
    private Set<String> skills = new TreeSet<>();

    protected TeamMember() {
        // for JPA
    }

    TeamMember(Team team, String username) {
        this.team = team;
        this.username = username;
    }

    public Long getId() {
        return id;
    }

    public Team getTeam() {
        return team;
    }

    public String getUsername() {
        return username;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public Set<String> getSkills() {
        return Set.copyOf(skills);
    }

    public void setSkills(Set<String> skills) {
        this.skills.clear();
        if (skills != null) {
            skills.stream().map(s -> s.trim().toUpperCase()).filter(s -> !s.isEmpty()).forEach(this.skills::add);
        }
    }

    public boolean hasSkill(String skill) {
        return skill == null || skills.contains(skill.toUpperCase());
    }
}
