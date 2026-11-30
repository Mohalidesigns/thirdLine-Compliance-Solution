package com.atheris.compliance.tenant.backend.modules.users.controller;

import com.atheris.compliance.tenant.backend.shared.rbac.Screen;
import com.atheris.compliance.tenant.backend.shared.rbac.ScreenDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/v1/rbac")
public class RbacController {

    @GetMapping("/catalog")
    public ResponseEntity<List<ScreenDto>> catalog() {
        List<ScreenDto> out = new ArrayList<>();
        for (Screen s : Screen.values()) {
            out.add(new ScreenDto(s.name(), s.label(), s.group(), s.route()));
        }
        return ResponseEntity.ok(out);
    }
}
