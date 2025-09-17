package com.hackrx.BajajFinserv.Controller;

import com.hackrx.BajajFinserv.DTOs.*;
import com.hackrx.BajajFinserv.Service.RagService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/hackrx")
public class HackrxController {
    private final RagService rag;

    public HackrxController(RagService rag) {
        this.rag = rag;
    }

    @PostMapping(value = "/run", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public RunResponse run(@Valid @RequestBody RunRequest req) {
        System.out.println("Inside Controller: Received request = " + req);
        return rag.answerQuestions(req);
    }
}
