-- Notifications for document uploads (refactoring step 4).
insert into notification_templates (type, channel, language, subject, body, created_at, created_by, updated_at, updated_by) values
    ('DOCUMENT_UPLOADED', 'IN_APP', 'en', null,
     '{{actor}} uploaded {{fileName}} (version {{versionNumber}}) to case {{caseNumber}}.',
     current_timestamp, 'system', current_timestamp, 'system'),
    ('DOCUMENT_UPLOADED', 'EMAIL', 'en', 'New document on case {{caseNumber}}',
     '<p>{{actor}} uploaded <strong>{{fileName}}</strong> (version {{versionNumber}}) to case <strong>{{caseNumber}}</strong>.</p><p><a href="{{caseUrl}}">Open the case</a></p>',
     current_timestamp, 'system', current_timestamp, 'system');

insert into notification_triggers (type, enabled, recipients, created_at, created_by, updated_at, updated_by) values
    ('DOCUMENT_UPLOADED', true, 'ASSIGNEE', current_timestamp, 'system', current_timestamp, 'system');
