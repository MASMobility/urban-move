package com.urbanmove.identity.adapters.in.account;

import java.util.List;

record CurrentUserBody(String userId, String email, List<String> roles) {}
