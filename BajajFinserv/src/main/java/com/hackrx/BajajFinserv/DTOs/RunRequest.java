package com.hackrx.BajajFinserv.DTOs;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class RunRequest {
    @NotBlank
    private String documents;
    @NotEmpty
    private List<String> questions;
    public String getDocuments() { return documents; }
    public List<String> getQuestions() { return questions; }
}
