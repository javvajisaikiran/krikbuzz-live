INSERT INTO teams (id, name, short_name, logo_ref, primary_color) VALUES
    (1, 'India', 'IND', 'IND', '#1D4ED8'),
    (2, 'Australia', 'AUS', 'AUS', '#CA8A04');

INSERT INTO players (team_id, name, playing_role, batting_order) VALUES
    (1, 'Rohit Sharma', 'Batter', 1),
    (1, 'Yashasvi Jaiswal', 'Batter', 2),
    (1, 'Virat Kohli', 'Batter', 3),
    (1, 'Suryakumar Yadav', 'Batter', 4),
    (1, 'Rishabh Pant', 'Wicketkeeper', 5),
    (1, 'Hardik Pandya', 'All-rounder', 6),
    (1, 'Ravindra Jadeja', 'All-rounder', 7),
    (1, 'Axar Patel', 'All-rounder', 8),
    (1, 'Kuldeep Yadav', 'Bowler', 9),
    (1, 'Jasprit Bumrah', 'Bowler', 10),
    (1, 'Arshdeep Singh', 'Bowler', 11),
    (2, 'Travis Head', 'Batter', 1),
    (2, 'David Warner', 'Batter', 2),
    (2, 'Mitchell Marsh', 'All-rounder', 3),
    (2, 'Glenn Maxwell', 'All-rounder', 4),
    (2, 'Marcus Stoinis', 'All-rounder', 5),
    (2, 'Tim David', 'Batter', 6),
    (2, 'Matthew Wade', 'Wicketkeeper', 7),
    (2, 'Pat Cummins', 'Bowler', 8),
    (2, 'Mitchell Starc', 'Bowler', 9),
    (2, 'Adam Zampa', 'Bowler', 10),
    (2, 'Josh Hazlewood', 'Bowler', 11);

INSERT INTO matches (id, title, team_a_id, team_b_id, status, current_innings_number, current_cycle, last_seq, overs_per_innings, simulated)
VALUES ('demo', 'India vs Australia — Simulated T20 Match', 1, 2, 'LIVE', 1, 1, 0, 20, TRUE);
