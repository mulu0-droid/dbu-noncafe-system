--
-- PostgreSQL database dump
--

\restrict 9iP7vgA1Vc7slvRp6fMs43ZFLQSpKXCQClohxcAm0l0R7vqLAFHHNoybVtgpJ8h

-- Dumped from database version 16.16 (Debian 16.16-1.pgdg13+1)
-- Dumped by pg_dump version 16.16 (Debian 16.16-1.pgdg13+1)

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: flyway_schema_history; Type: TABLE; Schema: public; Owner: registrar_demo
--

CREATE TABLE public.flyway_schema_history (
    installed_rank integer NOT NULL,
    version character varying(50),
    description character varying(200) NOT NULL,
    type character varying(20) NOT NULL,
    script character varying(1000) NOT NULL,
    checksum integer,
    installed_by character varying(100) NOT NULL,
    installed_on timestamp without time zone DEFAULT now() NOT NULL,
    execution_time integer NOT NULL,
    success boolean NOT NULL
);


ALTER TABLE public.flyway_schema_history OWNER TO registrar_demo;

--
-- Name: students; Type: TABLE; Schema: public; Owner: registrar_demo
--

CREATE TABLE public.students (
    student_id character varying(30) NOT NULL,
    full_name character varying(150) NOT NULL,
    university_email character varying(150),
    department character varying(100) NOT NULL,
    faculty character varying(120) NOT NULL,
    academic_year integer NOT NULL,
    academic_status character varying(20) NOT NULL,
    registration_status character varying(20) NOT NULL,
    demo_record boolean DEFAULT true NOT NULL,
    CONSTRAINT chk_academic_status CHECK (((academic_status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'PROBATION'::character varying, 'SUSPENDED'::character varying, 'DISMISSED'::character varying, 'WITHDRAWN'::character varying, 'GRADUATED'::character varying])::text[]))),
    CONSTRAINT chk_registration_status CHECK (((registration_status)::text = ANY ((ARRAY['REGISTERED'::character varying, 'NOT_REGISTERED'::character varying])::text[]))),
    CONSTRAINT chk_student_id_format CHECK (((student_id)::text ~ '^[A-Z0-9/]{1,30}$'::text)),
    CONSTRAINT students_academic_year_check CHECK (((academic_year >= 1) AND (academic_year <= 7))),
    CONSTRAINT students_demo_record_check CHECK ((demo_record = true))
);


ALTER TABLE public.students OWNER TO registrar_demo;

--
-- Name: TABLE students; Type: COMMENT; Schema: public; Owner: registrar_demo
--

COMMENT ON TABLE public.students IS 'DEMO DATA ONLY: fictional students for the Mock Registrar';


--
-- Data for Name: flyway_schema_history; Type: TABLE DATA; Schema: public; Owner: registrar_demo
--

COPY public.flyway_schema_history (installed_rank, version, description, type, script, checksum, installed_by, installed_on, execution_time, success) FROM stdin;
1	1	students	SQL	V1__students.sql	-201527160	registrar_demo	2026-12-01 09:32:50.845038	20	t
2	2	demo seed	SQL	V2__demo_seed.sql	551235416	registrar_demo	2026-12-01 09:32:50.917073	2	t
3	3	academic year integer	SQL	V3__academic_year_integer.sql	392675236	registrar_demo	2026-12-01 09:51:36.465143	61	t
\.


--
-- Data for Name: students; Type: TABLE DATA; Schema: public; Owner: registrar_demo
--

COPY public.students (student_id, full_name, university_email, department, faculty, academic_year, academic_status, registration_status, demo_record) FROM stdin;
DEMO0001	Selam Tadesse	demo0001@students.demo.invalid	Computer Science	Faculty of Computing	3	ACTIVE	REGISTERED	t
DEMO0002	Dawit Alemu	demo0002@students.demo.invalid	Information Technology	Faculty of Computing	4	DISMISSED	REGISTERED	t
DEMO0003	Hana Girma	demo0003@students.demo.invalid	Accounting	Faculty of Business and Economics	2	ACTIVE	REGISTERED	t
DEMO0004	Yonas Bekele	demo0004@students.demo.invalid	Economics	Faculty of Business and Economics	3	ACTIVE	REGISTERED	t
DEMO0005	Meron Haile	demo0005@students.demo.invalid	Mathematics	Faculty of Natural and Computational Sciences	1	ACTIVE	REGISTERED	t
DEMO0006	Kidus Worku	\N	History	Faculty of Social Sciences and Humanities	2	ACTIVE	REGISTERED	t
DEMO0007	Tigist Mulugeta	demo0007@students.demo.invalid	Biology	Faculty of Natural and Computational Sciences	5	GRADUATED	REGISTERED	t
DEMO0008	Abel Desta	demo0008@students.demo.invalid	Software Engineering	Faculty of Computing	3	WITHDRAWN	NOT_REGISTERED	t
DEMO0009	Rahel Fikre	demo0009@students.demo.invalid	Psychology	Faculty of Social Sciences and Humanities	2	SUSPENDED	NOT_REGISTERED	t
DEMO0010	Bethlehem Assefa	demo0010@students.demo.invalid	Management	Faculty of Business and Economics	4	ACTIVE	NOT_REGISTERED	t
DEMO0011	Nahom Tesfaye	demo0011@students.demo.invalid	Physics	Faculty of Natural and Computational Sciences	3	PROBATION	REGISTERED	t
DEMO0012	Liya Solomon	demo0012@students.demo.invalid	Computer Science	Faculty of Computing	1	ACTIVE	REGISTERED	t
DEMO0013	Samuel Getachew	demo0013@students.demo.invalid	Civil Engineering	Faculty of Engineering and Technology	4	ACTIVE	REGISTERED	t
DEMO0014	Eden Mekonnen	demo0014@students.demo.invalid	Accounting	Faculty of Business and Economics	1	ACTIVE	REGISTERED	t
DEMO0015	Henok Abate	demo0015@students.demo.invalid	Information Technology	Faculty of Computing	2	ACTIVE	REGISTERED	t
DEMO0016	Saron Negash	demo0016@students.demo.invalid	Biology	Faculty of Natural and Computational Sciences	2	ACTIVE	REGISTERED	t
DEMO0017	Biruk Lemma	demo0017@students.demo.invalid	Mechanical Engineering	Faculty of Engineering and Technology	5	ACTIVE	REGISTERED	t
DEMO0018	Mekdes Wolde	demo0018@students.demo.invalid	Psychology	Faculty of Social Sciences and Humanities	3	ACTIVE	REGISTERED	t
DEMO0019	Yared Seyoum	demo0019@students.demo.invalid	Economics	Faculty of Business and Economics	2	ACTIVE	REGISTERED	t
DEMO0020	Aster Berhanu	demo0020@students.demo.invalid	Mathematics	Faculty of Natural and Computational Sciences	4	ACTIVE	REGISTERED	t
\.


--
-- Name: flyway_schema_history flyway_schema_history_pk; Type: CONSTRAINT; Schema: public; Owner: registrar_demo
--

ALTER TABLE ONLY public.flyway_schema_history
    ADD CONSTRAINT flyway_schema_history_pk PRIMARY KEY (installed_rank);


--
-- Name: students students_pkey; Type: CONSTRAINT; Schema: public; Owner: registrar_demo
--

ALTER TABLE ONLY public.students
    ADD CONSTRAINT students_pkey PRIMARY KEY (student_id);


--
-- Name: flyway_schema_history_s_idx; Type: INDEX; Schema: public; Owner: registrar_demo
--

CREATE INDEX flyway_schema_history_s_idx ON public.flyway_schema_history USING btree (success);


--
-- PostgreSQL database dump complete
--

\unrestrict 9iP7vgA1Vc7slvRp6fMs43ZFLQSpKXCQClohxcAm0l0R7vqLAFHHNoybVtgpJ8h

