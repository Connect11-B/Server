package com.connect11.server.domain.inquiry.repository;

import com.connect11.server.domain.inquiry.entity.InquiryMessage;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InquiryMessageRepository extends JpaRepository<InquiryMessage, Long> {

    List<InquiryMessage> findByInquiryIdOrderByIdAsc(UUID inquiryId);
}
