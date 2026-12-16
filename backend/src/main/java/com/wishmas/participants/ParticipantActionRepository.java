package com.wishmas.participants;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ParticipantActionRepository extends JpaRepository<ParticipantAction, UUID> {}
