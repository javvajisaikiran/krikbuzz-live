CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(190) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'fan',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE teams (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    short_name VARCHAR(16) NOT NULL,
    logo_ref VARCHAR(255),
    primary_color VARCHAR(16),
    CONSTRAINT uk_teams_short_name UNIQUE (short_name)
);

CREATE TABLE players (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    team_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    playing_role VARCHAR(40) NOT NULL,
    batting_order INT NOT NULL,
    CONSTRAINT fk_players_team FOREIGN KEY (team_id) REFERENCES teams(id)
);
CREATE INDEX idx_players_team ON players(team_id, batting_order);

CREATE TABLE matches (
    id VARCHAR(64) PRIMARY KEY,
    title VARCHAR(160) NOT NULL,
    team_a_id BIGINT NOT NULL,
    team_b_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'LIVE',
    current_innings_id BIGINT,
    current_innings_number INT NOT NULL DEFAULT 1,
    current_cycle INT NOT NULL DEFAULT 1,
    last_seq BIGINT NOT NULL DEFAULT 0,
    overs_per_innings INT NOT NULL DEFAULT 20,
    simulated BOOLEAN NOT NULL DEFAULT TRUE,
    result_summary VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_matches_team_a FOREIGN KEY (team_a_id) REFERENCES teams(id),
    CONSTRAINT fk_matches_team_b FOREIGN KEY (team_b_id) REFERENCES teams(id)
);

CREATE TABLE innings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL,
    innings_number INT NOT NULL,
    match_cycle INT NOT NULL,
    batting_team_id BIGINT NOT NULL,
    bowling_team_id BIGINT NOT NULL,
    total_runs INT NOT NULL DEFAULT 0,
    wickets INT NOT NULL DEFAULT 0,
    legal_balls INT NOT NULL DEFAULT 0,
    extras_total INT NOT NULL DEFAULT 0,
    wides INT NOT NULL DEFAULT 0,
    no_balls INT NOT NULL DEFAULT 0,
    byes INT NOT NULL DEFAULT 0,
    leg_byes INT NOT NULL DEFAULT 0,
    target INT,
    status VARCHAR(32) NOT NULL DEFAULT 'IN_PROGRESS',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP NULL,
    CONSTRAINT fk_innings_match FOREIGN KEY (match_id) REFERENCES matches(id),
    CONSTRAINT fk_innings_batting_team FOREIGN KEY (batting_team_id) REFERENCES teams(id),
    CONSTRAINT fk_innings_bowling_team FOREIGN KEY (bowling_team_id) REFERENCES teams(id),
    CONSTRAINT uk_innings_match_cycle_num UNIQUE (match_id, match_cycle, innings_number)
);
CREATE INDEX idx_innings_match ON innings(match_id, id);

CREATE TABLE balls (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL,
    seq BIGINT NOT NULL,
    innings BIGINT NOT NULL,
    innings_number INT NOT NULL,
    match_cycle INT NOT NULL,
    over_number INT NOT NULL,
    ball_number INT NOT NULL,
    striker VARCHAR(100) NOT NULL,
    non_striker VARCHAR(100) NOT NULL,
    bowler VARCHAR(100) NOT NULL,
    batter_runs INT NOT NULL DEFAULT 0,
    extra_runs INT NOT NULL DEFAULT 0,
    extra_type VARCHAR(20),
    total_runs INT NOT NULL DEFAULT 0,
    is_wicket BOOLEAN NOT NULL DEFAULT FALSE,
    wicket_type VARCHAR(40),
    dismissed_player VARCHAR(100),
    is_legal BOOLEAN NOT NULL DEFAULT TRUE,
    commentary VARCHAR(500) NOT NULL,
    commentary_source VARCHAR(20) NOT NULL DEFAULT 'FALLBACK',
    commentary_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    commentary_attempts INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_balls_match FOREIGN KEY (match_id) REFERENCES matches(id),
    CONSTRAINT uk_balls_match_seq UNIQUE (match_id, seq)
);
CREATE INDEX idx_balls_match_innings_over ON balls(match_id, innings, over_number);
CREATE INDEX idx_balls_commentary_status ON balls(commentary_status, seq);

CREATE TABLE predictions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    match_id VARCHAR(64) NOT NULL,
    innings BIGINT NOT NULL,
    over_number INT NOT NULL,
    bucket VARCHAR(16) NOT NULL,
    points INT,
    actual_runs INT,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    scored_at TIMESTAMP NULL,
    CONSTRAINT fk_predictions_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_predictions_match FOREIGN KEY (match_id) REFERENCES matches(id),
    CONSTRAINT uk_predictions_unique UNIQUE (user_id, match_id, innings, over_number)
);
CREATE INDEX idx_predictions_scoring ON predictions(match_id, innings, over_number, status);
CREATE INDEX idx_predictions_user ON predictions(user_id, match_id);

CREATE TABLE chat_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    match_id VARCHAR(64) NOT NULL,
    user_name VARCHAR(100) NOT NULL,
    message VARCHAR(500) NOT NULL,
    moderation_status VARCHAR(20) NOT NULL DEFAULT 'APPROVED',
    moderation_reason VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_chat_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_chat_match FOREIGN KEY (match_id) REFERENCES matches(id)
);
CREATE INDEX idx_chat_match_created ON chat_messages(match_id, created_at);

CREATE TABLE innings_summaries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL,
    innings BIGINT NOT NULL,
    innings_number INT NOT NULL,
    summary_text TEXT NOT NULL,
    highlights_json TEXT NOT NULL,
    top_batter VARCHAR(160),
    top_bowler VARCHAR(160),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_summaries_match FOREIGN KEY (match_id) REFERENCES matches(id),
    CONSTRAINT uk_summaries_match_innings UNIQUE (match_id, innings)
);

CREATE TABLE simulator_locks (
    lock_name VARCHAR(64) PRIMARY KEY,
    owner_id VARCHAR(128) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
