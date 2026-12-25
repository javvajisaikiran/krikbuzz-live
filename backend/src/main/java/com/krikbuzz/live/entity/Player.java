package com.krikbuzz.live.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "players")
public class Player {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "team_id", nullable = false) private Team team;
    @Column(nullable = false, length = 100) private String name;
    @Column(name = "playing_role", nullable = false, length = 40) private String playingRole;
    @Column(name = "batting_order", nullable = false) private int battingOrder;

    public Player() {}
    public Long getId() { return id; } public void setId(Long id) { this.id = id; }
    public Team getTeam() { return team; } public void setTeam(Team team) { this.team = team; }
    public String getName() { return name; } public void setName(String name) { this.name = name; }
    public String getPlayingRole() { return playingRole; } public void setPlayingRole(String playingRole) { this.playingRole = playingRole; }
    public int getBattingOrder() { return battingOrder; } public void setBattingOrder(int battingOrder) { this.battingOrder = battingOrder; }
}
