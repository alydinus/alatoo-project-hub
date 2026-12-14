INSERT INTO program (unit_id, name, level)
SELECT u.id, 'Программная инженерия', 'BACHELOR'
FROM unit u
WHERE u.type = 'FACULTY'
  AND NOT EXISTS (SELECT 1 FROM program p WHERE p.unit_id = u.id AND p.name = 'Программная инженерия');

INSERT INTO program (unit_id, name, level)
SELECT u.id, 'Прикладной анализ данных', 'MASTER'
FROM unit u
WHERE u.type = 'FACULTY'
  AND NOT EXISTS (SELECT 1 FROM program p WHERE p.unit_id = u.id AND p.name = 'Прикладной анализ данных');

INSERT INTO app_user (email, full_name, role, created_at) VALUES
    ('student@example.com', 'Студент Демо', 'STUDENT', now()),
    ('student2@example.com', 'Второй студент', 'STUDENT', now()),
    ('supervisor@example.com', 'Научный руководитель', 'SUPERVISOR', now()),
    ('moderator@example.com', 'Модератор факультета', 'FACULTY_MODERATOR', now()),
    ('manager@example.com', 'Менеджер 4iC', 'INCUBATOR_MANAGER', now()),
    ('partner@example.com', 'Партнёр', 'PARTNER', now()),
    ('admin@example.com', 'Администратор', 'ADMIN', now())
ON CONFLICT (email) DO NOTHING;

INSERT INTO tag (kind, name) VALUES
    ('DOMAIN', 'Образование'),
    ('DOMAIN', 'Здравоохранение'),
    ('DOMAIN', 'Экология'),
    ('TECHNOLOGY', 'Java'),
    ('TECHNOLOGY', 'Машинное обучение'),
    ('TECHNOLOGY', 'React')
ON CONFLICT (kind, name) DO NOTHING;

DO $$
DECLARE
    pid bigint;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM project_translation WHERE lang = 'en' AND title = 'Learning platform for university courses') THEN
        INSERT INTO project (type, status, year, unit_id, program_id, visibility, source, public_consent_at, created_by, created_at, updated_at)
        VALUES ('THESIS', 'RECRUITING', 2026,
                (SELECT id FROM unit WHERE type = 'FACULTY'),
                (SELECT id FROM program WHERE name = 'Программная инженерия'),
                'PUBLIC', 'MANUAL', now(),
                (SELECT id FROM app_user WHERE email = 'student@example.com'), now(), now())
        RETURNING id INTO pid;
        INSERT INTO project_translation (project_id, lang, title, abstract) VALUES
            (pid, 'ru', 'Платформа обучения для университетских курсов', 'Система помогает студентам выбирать курсы и отслеживать прогресс в обучении.'),
            (pid, 'en', 'Learning platform for university courses', 'The system helps students choose courses and track their learning progress.');
        INSERT INTO project_member (project_id, user_id, full_name, role) VALUES
            (pid, (SELECT id FROM app_user WHERE email = 'student@example.com'), 'Студент Демо', 'LEADER'),
            (pid, (SELECT id FROM app_user WHERE email = 'supervisor@example.com'), 'Научный руководитель', 'SUPERVISOR');
        INSERT INTO project_tag (project_id, tag_id) SELECT pid, t.id FROM tag t WHERE t.name IN ('Образование', 'Java');
        INSERT INTO attachment (project_id, kind, url, internal) VALUES
            (pid, 'GITHUB', 'https://github.com/example/learning-platform', false),
            (pid, 'THESIS_TEXT', 'https://files.example.edu/learning-platform-thesis.pdf', true);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM project_translation WHERE lang = 'ru' AND title = 'Анализ медицинских снимков с помощью нейронных сетей') THEN
        INSERT INTO project (type, status, year, unit_id, program_id, visibility, source, created_by, created_at, updated_at)
        VALUES ('THESIS', 'IN_PROGRESS', 2025,
                (SELECT id FROM unit WHERE type = 'FACULTY'),
                (SELECT id FROM program WHERE name = 'Прикладной анализ данных'),
                'INTERNAL', 'SUBMISSION',
                (SELECT id FROM app_user WHERE email = 'student2@example.com'), now(), now())
        RETURNING id INTO pid;
        INSERT INTO project_translation (project_id, lang, title, abstract) VALUES
            (pid, 'ru', 'Анализ медицинских снимков с помощью нейронных сетей', 'Работа посвящена распознаванию признаков заболеваний на медицинских снимках.');
        INSERT INTO project_member (project_id, user_id, full_name, role) VALUES
            (pid, (SELECT id FROM app_user WHERE email = 'student2@example.com'), 'Второй студент', 'LEADER'),
            (pid, (SELECT id FROM app_user WHERE email = 'supervisor@example.com'), 'Научный руководитель', 'SUPERVISOR');
        INSERT INTO project_tag (project_id, tag_id) SELECT pid, t.id FROM tag t WHERE t.name IN ('Здравоохранение', 'Машинное обучение');
    END IF;

    IF NOT EXISTS (SELECT 1 FROM project_translation WHERE lang = 'en' AND title = 'Water quality sensors for Issyk-Kul') THEN
        INSERT INTO project (type, status, year, unit_id, visibility, source, public_consent_at, created_by, created_at, updated_at)
        VALUES ('STARTUP', 'OPEN_FOR_CONTINUATION', 2024,
                (SELECT id FROM unit WHERE type = 'CENTER'),
                'PUBLIC', 'MANUAL', now(),
                (SELECT id FROM app_user WHERE email = 'manager@example.com'), now(), now())
        RETURNING id INTO pid;
        INSERT INTO project_translation (project_id, lang, title, abstract) VALUES
            (pid, 'ky', 'Ысык-Көлдүн суу сапатынын датчиктери', 'Суунун сапатын үзгүлтүксүз өлчөөчү арзан датчиктер.'),
            (pid, 'en', 'Water quality sensors for Issyk-Kul', 'Low-cost sensors that measure water quality continuously.');
        INSERT INTO project_member (project_id, user_id, full_name, role) VALUES
            (pid, NULL, 'Айбек Касымов', 'LEADER');
        INSERT INTO project_tag (project_id, tag_id) SELECT pid, t.id FROM tag t WHERE t.name IN ('Экология');
    END IF;

    IF NOT EXISTS (SELECT 1 FROM project_translation WHERE lang = 'en' AND title = 'Student mobility statistics dashboard') THEN
        INSERT INTO project (type, status, year, unit_id, program_id, visibility, source, created_by, created_at, updated_at)
        VALUES ('RESEARCH', 'MODERATION', 2026,
                (SELECT id FROM unit WHERE type = 'FACULTY'),
                (SELECT id FROM program WHERE name = 'Прикладной анализ данных'),
                'INTERNAL', 'SUBMISSION',
                (SELECT id FROM app_user WHERE email = 'student2@example.com'), now(), now())
        RETURNING id INTO pid;
        INSERT INTO project_translation (project_id, lang, title, abstract) VALUES
            (pid, 'ru', 'Панель статистики студенческой мобильности', 'Исследование и панель визуализации данных о студенческом обмене.'),
            (pid, 'en', 'Student mobility statistics dashboard', 'A research prototype that visualises student exchange data.');
        INSERT INTO project_member (project_id, user_id, full_name, role) VALUES
            (pid, (SELECT id FROM app_user WHERE email = 'student2@example.com'), 'Второй студент', 'LEADER');
        INSERT INTO project_tag (project_id, tag_id) SELECT pid, t.id FROM tag t WHERE t.name IN ('Образование', 'Машинное обучение');
    END IF;

    IF NOT EXISTS (SELECT 1 FROM project_translation WHERE lang = 'en' AND title = 'Clinic appointment booking app') THEN
        INSERT INTO project (type, status, year, unit_id, visibility, source, public_consent_at, created_by, created_at, updated_at)
        VALUES ('PARTNER_TASK', 'RECRUITING', 2026,
                (SELECT id FROM unit WHERE type = 'CENTER'),
                'PUBLIC', 'MANUAL', now(),
                (SELECT id FROM app_user WHERE email = 'manager@example.com'), now(), now())
        RETURNING id INTO pid;
        INSERT INTO project_translation (project_id, lang, title, abstract) VALUES
            (pid, 'ru', 'Приложение для записи в клинику', 'Задача партнёра: веб-приложение для записи пациентов на приём к врачу.'),
            (pid, 'en', 'Clinic appointment booking app', 'Partner task: a web app that lets patients book doctor appointments.');
        INSERT INTO project_member (project_id, user_id, full_name, role) VALUES
            (pid, NULL, 'Команда партнёра', 'MEMBER');
        INSERT INTO project_tag (project_id, tag_id) SELECT pid, t.id FROM tag t WHERE t.name IN ('Здравоохранение', 'React');
    END IF;

    IF NOT EXISTS (SELECT 1 FROM project_translation WHERE lang = 'ru' AND title = 'Архив старых дипломных проектов') THEN
        INSERT INTO project (type, status, year, unit_id, program_id, visibility, source, created_by, created_at, updated_at)
        VALUES ('THESIS', 'DEFENDED', 2023,
                (SELECT id FROM unit WHERE type = 'FACULTY'),
                (SELECT id FROM program WHERE name = 'Программная инженерия'),
                'HIDDEN', 'IMPORT',
                (SELECT id FROM app_user WHERE email = 'moderator@example.com'), now(), now())
        RETURNING id INTO pid;
        INSERT INTO project_translation (project_id, lang, title, abstract) VALUES
            (pid, 'ky', 'Бүтүрүүчү долбоорлордун архиви', 'Мурунку дипломдук иштерди издөө системасы.'),
            (pid, 'ru', 'Архив старых дипломных проектов', 'Поиск по прошлым дипломным работам факультета.');
        INSERT INTO project_member (project_id, user_id, full_name, role) VALUES
            (pid, NULL, 'Бывший выпускник', 'LEADER');
        INSERT INTO project_tag (project_id, tag_id) SELECT pid, t.id FROM tag t WHERE t.name IN ('Java');
    END IF;
END $$;
