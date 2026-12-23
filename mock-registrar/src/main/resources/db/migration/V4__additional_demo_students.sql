-- Additional fictional demo students.
-- Reserved .invalid email domain: these addresses cannot receive real email.
-- Academic years are assigned independently of student ID prefixes.

INSERT INTO students
(student_id, full_name, university_email, department, faculty, academic_year, academic_status, registration_status)
VALUES
('1500345','Abel Tadesse','1500345@students.demo.invalid','Software Engineering','Faculty of Computing',3,'ACTIVE','REGISTERED'),
('1500346','Hana Bekele','1500346@students.demo.invalid','Computer Science','Faculty of Computing',2,'ACTIVE','REGISTERED'),
('1500347','Dawit Alemu','1500347@students.demo.invalid','Information Technology','Faculty of Computing',4,'ACTIVE','REGISTERED'),
('1500348','Mekdes Girma','1500348@students.demo.invalid','Software Engineering','Faculty of Computing',1,'ACTIVE','REGISTERED'),
('1500349','Samuel Tesfaye','1500349@students.demo.invalid','Computer Science','Faculty of Computing',5,'ACTIVE','REGISTERED'),
('1500350','Selamawit Kebede','1500350@students.demo.invalid','Information Technology','Faculty of Computing',2,'ACTIVE','NOT_REGISTERED'),
('1600345','Yohannes Worku','1600345@students.demo.invalid','Software Engineering','Faculty of Computing',4,'ACTIVE','REGISTERED'),
('1600346','Rahel Demissie','1600346@students.demo.invalid','Computer Science','Faculty of Computing',1,'ACTIVE','REGISTERED'),
('1600347','Biruk Getachew','1600347@students.demo.invalid','Information Technology','Faculty of Computing',3,'ACTIVE','REGISTERED'),
('1600348','Mimi Abebe','1600348@students.demo.invalid','Software Engineering','Faculty of Computing',2,'ACTIVE','REGISTERED'),
('1600349','Henok Fikru','1600349@students.demo.invalid','Computer Science','Faculty of Computing',5,'PROBATION','REGISTERED'),
('1600350','Eden Mulatu','1600350@students.demo.invalid','Information Technology','Faculty of Computing',1,'ACTIVE','REGISTERED'),
('1700345','Natnael Solomon','1700345@students.demo.invalid','Software Engineering','Faculty of Computing',2,'ACTIVE','REGISTERED'),
('1700346','Meron Assefa','1700346@students.demo.invalid','Computer Science','Faculty of Computing',4,'ACTIVE','REGISTERED'),
('1700347','Fitsum Bekele','1700347@students.demo.invalid','Information Technology','Faculty of Computing',1,'ACTIVE','REGISTERED'),
('1700348','Tigist Hailu','1700348@students.demo.invalid','Software Engineering','Faculty of Computing',3,'ACTIVE','REGISTERED'),
('1700349','Abenezer Kassa','1700349@students.demo.invalid','Computer Science','Faculty of Computing',2,'SUSPENDED','NOT_REGISTERED'),
('1700350','Liya Mekonnen','1700350@students.demo.invalid','Information Technology','Faculty of Computing',5,'ACTIVE','REGISTERED'),
('1800345','Bereket Degu','1800345@students.demo.invalid','Software Engineering','Faculty of Computing',1,'ACTIVE','REGISTERED'),
('1800346','Saron Tesfaye','1800346@students.demo.invalid','Computer Science','Faculty of Computing',3,'ACTIVE','REGISTERED'),
('1800347','Nahom Girma','1800347@students.demo.invalid','Information Technology','Faculty of Computing',2,'ACTIVE','REGISTERED'),
('1800348','Martha Alemu','1800348@students.demo.invalid','Software Engineering','Faculty of Computing',4,'ACTIVE','REGISTERED'),
('1800349','Robel Tadesse','1800349@students.demo.invalid','Computer Science','Faculty of Computing',1,'DISMISSED','REGISTERED'),
('1800350','Hirut Worku','1800350@students.demo.invalid','Information Technology','Faculty of Computing',5,'ACTIVE','REGISTERED'),
('1900345','Eyob Getachew','1900345@students.demo.invalid','Software Engineering','Faculty of Computing',4,'ACTIVE','REGISTERED'),
('1900346','Bethlehem Abebe','1900346@students.demo.invalid','Accounting','Faculty of Business and Economics',2,'ACTIVE','REGISTERED'),
('1900347','Mulugeta Fikru','1900347@students.demo.invalid','Information Technology','Faculty of Computing',3,'ACTIVE','NOT_REGISTERED'),
('1900348','Hana Solomon','1900348@students.demo.invalid','Biology','Faculty of Natural and Computational Sciences',1,'GRADUATED','REGISTERED'),
('1900349','Kaleb Demissie','1900349@students.demo.invalid','Computer Science','Faculty of Computing',4,'ACTIVE','REGISTERED'),
('1900350','Dagmawi Kebede','1900350@students.demo.invalid','Economics','Faculty of Business and Economics',2,'ACTIVE','REGISTERED')
ON CONFLICT (student_id) DO NOTHING;
