-- Fictional demo students. IDs start with DEMO and emails use the reserved ".invalid" domain,
-- so nothing here can be mistaken for, or delivered to, a real person.
INSERT INTO students (student_id, full_name, university_email, department, faculty, academic_year, academic_status, registration_status) VALUES
 ('DEMO0001','Selam Tadesse',     'demo0001@students.demo.invalid','Computer Science',     'Faculty of Computing',                         3,'ACTIVE',   'REGISTERED'),     -- eligible
 ('DEMO0002','Dawit Alemu',       'demo0002@students.demo.invalid','Information Technology','Faculty of Computing',                         4,'DISMISSED','REGISTERED'),     -- ineligible: dismissed
 ('DEMO0003','Hana Girma',        'demo0003@students.demo.invalid','Accounting',           'Faculty of Business and Economics',            2,'ACTIVE',   'REGISTERED'),     -- use with a closed registration period
 ('DEMO0004','Yonas Bekele',      'demo0004@students.demo.invalid','Economics',            'Faculty of Business and Economics',            3,'ACTIVE',   'REGISTERED'),     -- use to test duplicate applications
 ('DEMO0005','Meron Haile',       'demo0005@students.demo.invalid','Mathematics',          'Faculty of Natural and Computational Sciences',1,'ACTIVE',   'REGISTERED'),     -- use with the outage switch
 ('DEMO0006','Kidus Worku',       NULL,                            'History',              'Faculty of Social Sciences and Humanities',    2,'ACTIVE',   'REGISTERED'),     -- no university email on file
 ('DEMO0007','Tigist Mulugeta',   'demo0007@students.demo.invalid','Biology',              'Faculty of Natural and Computational Sciences',5,'GRADUATED','REGISTERED'),     -- graduated
 ('DEMO0008','Abel Desta',        'demo0008@students.demo.invalid','Software Engineering', 'Faculty of Computing',                         3,'WITHDRAWN','NOT_REGISTERED'), -- withdrawn
 ('DEMO0009','Rahel Fikre',       'demo0009@students.demo.invalid','Psychology',           'Faculty of Social Sciences and Humanities',    2,'SUSPENDED','NOT_REGISTERED'), -- suspended
 ('DEMO0010','Bethlehem Assefa',  'demo0010@students.demo.invalid','Management',           'Faculty of Business and Economics',            4,'ACTIVE',   'NOT_REGISTERED'), -- not registered this semester
 ('DEMO0011','Nahom Tesfaye',     'demo0011@students.demo.invalid','Physics',              'Faculty of Natural and Computational Sciences',3,'PROBATION','REGISTERED'),     -- academic probation
 ('DEMO0012','Liya Solomon',      'demo0012@students.demo.invalid','Computer Science',     'Faculty of Computing',                         1,'ACTIVE',   'REGISTERED'),
 ('DEMO0013','Samuel Getachew',   'demo0013@students.demo.invalid','Civil Engineering',    'Faculty of Engineering and Technology',        4,'ACTIVE',   'REGISTERED'),
 ('DEMO0014','Eden Mekonnen',     'demo0014@students.demo.invalid','Accounting',           'Faculty of Business and Economics',            1,'ACTIVE',   'REGISTERED'),
 ('DEMO0015','Henok Abate',       'demo0015@students.demo.invalid','Information Technology','Faculty of Computing',                         2,'ACTIVE',   'REGISTERED'),
 ('DEMO0016','Saron Negash',      'demo0016@students.demo.invalid','Biology',              'Faculty of Natural and Computational Sciences',2,'ACTIVE',   'REGISTERED'),
 ('DEMO0017','Biruk Lemma',       'demo0017@students.demo.invalid','Mechanical Engineering','Faculty of Engineering and Technology',       5,'ACTIVE',   'REGISTERED'),
 ('DEMO0018','Mekdes Wolde',      'demo0018@students.demo.invalid','Psychology',           'Faculty of Social Sciences and Humanities',    3,'ACTIVE',   'REGISTERED'),
 ('DEMO0019','Yared Seyoum',      'demo0019@students.demo.invalid','Economics',            'Faculty of Business and Economics',            2,'ACTIVE',   'REGISTERED'),
 ('DEMO0020','Aster Berhanu',     'demo0020@students.demo.invalid','Mathematics',          'Faculty of Natural and Computational Sciences',4,'ACTIVE',   'REGISTERED');
-- Non-existent IDs for "not found" tests: DEMO9999, DEMO0021 (deliberately NOT inserted).
