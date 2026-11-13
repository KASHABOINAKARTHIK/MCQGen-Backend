package com.mcqgen.entity;

/** Time allowed per question; the quiz time limit is questions x this value. */
public enum Difficulty {
    EASY(40), MEDIUM(60), HARD(80);

    private final int secondsPerQuestion;
    Difficulty(int s) { this.secondsPerQuestion = s; }
    public int secondsPerQuestion() { return secondsPerQuestion; }
}
