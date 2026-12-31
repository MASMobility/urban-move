package com.urbanmove.identity.adapters.in;

import java.util.List;

record CurrentUserBody(String userId, String email, List<String> roles) {}
