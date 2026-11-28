package com.example.final_project.repository.projection;

/** Material counts per status for one event; HQL count() returns Long. */
public record MaterialStatusCountRow(
        Long total,
        Long pending,
        Long onGoing,
        Long done,
        Long issue
) {
}
