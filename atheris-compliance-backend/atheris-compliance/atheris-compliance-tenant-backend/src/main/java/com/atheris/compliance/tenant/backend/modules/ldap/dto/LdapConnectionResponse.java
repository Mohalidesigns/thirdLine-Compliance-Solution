package com.atheris.compliance.tenant.backend.modules.ldap.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class LdapConnectionResponse {

    @Builder.Default
    private boolean enabled = false;

    private String authType;
    private String url;
    private String bindDn;
    private String userSearchBase;
    private String userSearchFilterAttribute;
    private String fullNameAttribute;
}
