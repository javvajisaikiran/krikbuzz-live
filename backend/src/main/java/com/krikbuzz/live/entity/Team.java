package com.krikbuzz.live.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "teams")
public class Team {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 100) private String name;
    @Column(name = "short_name", nullable = false, unique = true, length = 16) private String shortName;
    @Column(name = "logo_ref") private String logoRef;
    @Column(name = "primary_color", length = 16) private String primaryColor;

    public Team() {}
    public Long getId() { return id; } public void setId(Long id) { this.id = id; }
    public String getName() { return name; } public void setName(String name) { this.name = name; }
    public String getShortName() { return shortName; } public void setShortName(String shortName) { this.shortName = shortName; }
    public String getLogoRef() { return logoRef; } public void setLogoRef(String logoRef) { this.logoRef = logoRef; }
    public String getPrimaryColor() { return primaryColor; } public void setPrimaryColor(String primaryColor) { this.primaryColor = primaryColor; }
}
