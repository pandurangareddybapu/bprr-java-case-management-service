package com.bprr.casemanagement.cases.domain;

import com.bprr.casemanagement.shared.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A person or organisation involved in a case, e.g. the claimant. */
@Entity
@Table(name = "case_parties")
public class CaseParty extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "case_id", nullable = false, updatable = false)
    private CaseFile caseFile;

    @Column(nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PartyRole role;

    @Column(length = 200)
    private String organisation;

    @Column(length = 254)
    private String email;

    @Column(length = 50)
    private String phone;

    protected CaseParty() {
        // for JPA
    }

    public CaseParty(CaseFile caseFile, String name, PartyRole role, String organisation, String email, String phone) {
        this.caseFile = caseFile;
        this.name = name;
        this.role = role;
        this.organisation = organisation;
        this.email = email;
        this.phone = phone;
    }

    public Long getId() {
        return id;
    }

    public CaseFile getCaseFile() {
        return caseFile;
    }

    public String getName() {
        return name;
    }

    public PartyRole getRole() {
        return role;
    }

    public String getOrganisation() {
        return organisation;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }
}
