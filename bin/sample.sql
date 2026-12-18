INSERT INTO subjects(title) VALUES ('Core Java'),('Database systems');
INSERT INTO exams(subject_id,title,minutes_allowed,pass_percent,published) SELECT id,'Java essentials',5,60,1 FROM subjects WHERE title='Core Java';
INSERT INTO exams(subject_id,title,minutes_allowed,pass_percent,published) SELECT id,'SQL fundamentals',5,60,1 FROM subjects WHERE title='Database systems';
SET @j=(SELECT id FROM exams WHERE title='Java essentials');
SET @s=(SELECT id FROM exams WHERE title='SQL fundamentals');
INSERT INTO questions(exam_id,prompt,a,b,c,d,correct) VALUES
(@j,'Which keyword creates a subclass?','implements','extends','super','classOf','B'),
(@j,'What does 7 / 2 evaluate to when both operands are int?','3.5','4','3','2','C'),
(@j,'Which collection excludes duplicate elements?','Set','List','ArrayList','Vector','A'),
(@j,'Which keyword prevents a class from being extended?','private','public','static','final','D'),
(@j,'Which JDBC interface supports parameterized SQL?','ResultSet','PreparedStatement','Driver','Savepoint','B'),
(@s,'Which clause filters groups after aggregation?','WHERE','ORDER BY','HAVING','LIMIT','C'),
(@s,'Which statement makes transaction changes permanent?','COMMIT','ROLLBACK','SAVEPOINT','BEGIN','A'),
(@s,'Which join includes unmatched rows from the left table?','INNER JOIN','LEFT JOIN','CROSS JOIN','RIGHT JOIN','B'),
(@s,'Which constraint links a child row to a parent key?','DEFAULT','NOT NULL','CHECK','FOREIGN KEY','D'),
(@s,'Which aggregate counts every row, including rows with NULL values?','SUM(1+NULL)','COUNT(*)','AVG(id)','MAX(id)','B');
