package com.mcqgen.service;

import java.util.List;

/** Internal question model (includes the answer). */
public record Question(String id, String questionText, List<String> options, int correctIndex, String explanation) {}
