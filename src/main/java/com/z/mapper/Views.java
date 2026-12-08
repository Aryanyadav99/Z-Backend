package com.z.mapper;

import com.z.dto.AuthDto.UserView;
import com.z.dto.ProblemDto;
import com.z.entity.Problem;
import com.z.entity.User;

/** Entity -> API view mapping. Entities are never returned from controllers. */
public final class Views {
  private Views() {}
  public static UserView user(User u) { return new UserView(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole(), u.getCreatedAt()); }
  public static ProblemDto.ProblemView problem(Problem p) {
    return new ProblemDto.ProblemView(p.getId(), p.getTitle(), p.getDescription(), p.getUrl(), p.getDifficulty(), p.getPattern(), p.getCreatedAt(), p.getUpdatedAt());
  }

}
