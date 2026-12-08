package com.z.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record PageView<T>(List<T> items, int page, int size, long total) {
  public static <T> PageView<T> of(Page<T> p) { return new PageView<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements()); }
}
