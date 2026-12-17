package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.application.CaseCommands.AddComment;
import com.bprr.casemanagement.cases.application.CaseViews.CommentView;
import com.bprr.casemanagement.cases.domain.CaseComment;
import com.bprr.casemanagement.cases.domain.CaseEventType;
import com.bprr.casemanagement.cases.infrastructure.CaseCommentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Comments (notes) on a case. */
@Service
@Transactional
public class CaseCommentService {

    private final CaseCommentRepository comments;
    private final CaseQueries queries;
    private final CaseHistoryService history;
    private final CaseViewMapper mapper;

    CaseCommentService(CaseCommentRepository comments, CaseQueries queries, CaseHistoryService history,
                       CaseViewMapper mapper) {
        this.comments = comments;
        this.queries = queries;
        this.history = history;
        this.mapper = mapper;
    }

    public CommentView add(Long caseId, AddComment command) {
        var caseFile = queries.require(caseId);
        var comment = comments.save(new CaseComment(caseFile, command.text(), command.internal()));
        history.record(caseFile, CaseEventType.NOTE_ADDED, null, null, command.internal() ? "internal note" : "note");
        return mapper.toView(comment);
    }

    @Transactional(readOnly = true)
    public List<CommentView> list(Long caseId) {
        queries.require(caseId);
        return comments.findByCaseFileIdOrderByCreatedAtAsc(caseId).stream().map(mapper::toView).toList();
    }
}
