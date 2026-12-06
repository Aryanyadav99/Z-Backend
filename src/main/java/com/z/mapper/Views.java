package com.z.mapper;

import com.z.dto.AuthDto.UserView;
import com.z.entity.User;

/** Entity -> API view mapping. Entities are never returned from controllers. */
public final class Views {
  private Views() {}
  public static UserView user(User u) { return new UserView(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole(), u.getCreatedAt()); }

}
