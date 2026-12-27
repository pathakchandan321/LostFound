package com.lostFound.lostFound.Entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class StoryPhoto {
    @Id private String filename;
    @Column(nullable = false, length = 5242880)
    private byte[] content;
}
