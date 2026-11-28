package com.example.final_project.entity;

import com.alibaba.fastjson2.JSONObject;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of the event table. */
@Entity
@Table(name = "event")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "event_id")
    private Integer eventId;

    @Column(name = "event_name", nullable = false)
    private String eventName;

    @Column(name = "start_date", nullable = false)
    private LocalDateTime startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDateTime endDate;

    @Column(name = "duration")
    private String duration;

    @Column(name = "address")
    private String address;

    @Column(name = "poster")
    private String poster;

    @Column(name = "description")
    private String description;

    @Column(name = "is_open")
    private Boolean isOpen;

    @Column(name = "is_post")
    private Boolean isPost;

    @Column(name = "max_attendee", nullable = false)
    private Integer maxAttendee;

    /** Registration form definition. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "registration_form", columnDefinition = "jsonb")
    private JSONObject registrationForm;

    // filled by the database default on insert
    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "cate_id", nullable = false)
    private Integer categoryId;

    @Column(name = "org_id", nullable = false)
    private Integer orgId;
}
