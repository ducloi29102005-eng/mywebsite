package com.example.mywebsite.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true, value = {"pageable", "sort"})
public class RestPage<T> extends PageImpl<T> {

    @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
    public RestPage(@JsonProperty("content") List<T> content,
                    @JsonProperty("number") int number,
                    @JsonProperty("size") int size,
                    @JsonProperty("totalElements") long totalElements) {
        super(content != null ? new ArrayList<>(content) : new ArrayList<>(),
                PageRequest.of(Math.max(number, 0), Math.max(size, 1)),
                totalElements);
    }

    public RestPage(Page<T> page) {
        super(new ArrayList<>(page.getContent()), page.getPageable(), page.getTotalElements());
    }

    @Override
    public List<T> getContent() {
        return new ArrayList<>(super.getContent());
    }
}