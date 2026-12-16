CREATE TABLE skill_nodes (
                             id BIGSERIAL PRIMARY KEY,
                             slug VARCHAR(64) NOT NULL UNIQUE,
                             display_name VARCHAR(80) NOT NULL,
                             category VARCHAR(32) NOT NULL,
                             aliases TEXT NOT NULL DEFAULT '',
                             description VARCHAR(240),
                             created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE skill_edges (
                             id BIGSERIAL PRIMARY KEY,
                             source_skill_id BIGINT NOT NULL REFERENCES skill_nodes(id) ON DELETE CASCADE,
                             target_skill_id BIGINT NOT NULL REFERENCES skill_nodes(id) ON DELETE CASCADE,
                             relation_type VARCHAR(24) NOT NULL,
                             weight NUMERIC(3, 2) NOT NULL CHECK (weight > 0 AND weight <= 1.00),
                             CONSTRAINT uq_skill_edges UNIQUE (source_skill_id, target_skill_id, relation_type)
);

CREATE INDEX idx_skill_nodes_category ON skill_nodes(category);
CREATE INDEX idx_skill_edges_source ON skill_edges(source_skill_id);
CREATE INDEX idx_skill_edges_target ON skill_edges(target_skill_id);

-- Seed canonical engineering skills with common resume/JD aliases
INSERT INTO skill_nodes (slug, display_name, category, aliases, description) VALUES
                                                                                 ('java', 'Java', 'LANGUAGE', 'java,java 8,java 11,java 17,java 21,jdk,core java', 'Object-oriented JVM programming language'),
                                                                                 ('kotlin', 'Kotlin', 'LANGUAGE', 'kotlin,kt', 'Modern JVM & Android programming language'),
                                                                                 ('python', 'Python', 'LANGUAGE', 'python,python3,py', 'General-purpose language for backend, scripting & AI'),
                                                                                 ('javascript', 'JavaScript', 'LANGUAGE', 'javascript,js,es6,ecmascript', 'Core web scripting language'),
                                                                                 ('typescript', 'TypeScript', 'LANGUAGE', 'typescript,ts', 'Statically typed superset of JavaScript'),
                                                                                 ('go', 'Go', 'LANGUAGE', 'go,golang', 'Compiled concurrent systems & backend language'),
                                                                                 ('rust', 'Rust', 'LANGUAGE', 'rust,rustlang', 'Memory-safe systems programming language'),
                                                                                 ('cpp', 'C++', 'LANGUAGE', 'c++,cpp,cplusplus', 'High-performance systems & algorithmic language'),
                                                                                 ('sql', 'SQL', 'DATABASE', 'sql,structured query language,rdbms', 'Relational database querying & modeling'),

                                                                                 ('spring-boot', 'Spring Boot', 'BACKEND', 'spring boot,springboot,spring,spring framework,spring mvc', 'Production Java backend framework'),
                                                                                 ('hibernate', 'Hibernate / JPA', 'BACKEND', 'hibernate,jpa,spring data jpa', 'Java ORM and persistence layer'),
                                                                                 ('nodejs', 'Node.js', 'BACKEND', 'node,node.js,nodejs', 'JavaScript server-side runtime'),
                                                                                 ('express', 'Express.js', 'BACKEND', 'express,express.js,expressjs', 'Minimal Node.js web framework'),
                                                                                 ('nestjs', 'NestJS', 'BACKEND', 'nestjs,nest.js,nest', 'TypeScript enterprise Node.js framework'),
                                                                                 ('django', 'Django', 'BACKEND', 'django,drf,django rest framework', 'Batteries-included Python web framework'),
                                                                                 ('fastapi', 'FastAPI', 'BACKEND', 'fastapi,fast api', 'High-performance async Python API framework'),
                                                                                 ('rest-api', 'REST APIs', 'BACKEND', 'rest,rest api,rest apis,restful,http apis', 'HTTP resource-oriented API design'),
                                                                                 ('graphql', 'GraphQL', 'BACKEND', 'graphql,gql,apollo', 'Typed query language for APIs'),
                                                                                 ('microservices', 'Microservices', 'BACKEND', 'microservices,microservice,distributed backend', 'Independently deployable service architecture'),

                                                                                 ('html-css', 'HTML & CSS', 'FRONTEND', 'html,css,html5,css3,html/css,html & css', 'Core web markup and styling'),
                                                                                 ('react', 'React', 'FRONTEND', 'react,react.js,reactjs', 'Component-based UI library'),
                                                                                 ('nextjs', 'Next.js', 'FRONTEND', 'next,next.js,nextjs', 'Full-stack React framework with SSR/RSC'),
                                                                                 ('vue', 'Vue.js', 'FRONTEND', 'vue,vue.js,vuejs,nuxt', 'Progressive frontend JavaScript framework'),
                                                                                 ('angular', 'Angular', 'FRONTEND', 'angular,angularjs,ng', 'TypeScript enterprise frontend framework'),
                                                                                 ('tailwind', 'Tailwind CSS', 'FRONTEND', 'tailwind,tailwindcss,tailwind css', 'Utility-first CSS framework'),
                                                                                 ('redux', 'Redux / State Mgmt', 'FRONTEND', 'redux,redux toolkit,zustand,tanstack query,react query', 'Frontend state & server-cache management'),

                                                                                 ('postgresql', 'PostgreSQL', 'DATABASE', 'postgresql,postgres,psql,pg', 'Advanced open-source relational database'),
                                                                                 ('mysql', 'MySQL', 'DATABASE', 'mysql,mariadb', 'Popular open-source relational database'),
                                                                                 ('mongodb', 'MongoDB', 'DATABASE', 'mongodb,mongo,nosql', 'Document-oriented NoSQL database'),
                                                                                 ('redis', 'Redis', 'DATABASE', 'redis,in-memory cache,valkey', 'In-memory key-value store, cache & pub/sub'),
                                                                                 ('elasticsearch', 'Elasticsearch', 'DATABASE', 'elasticsearch,opensearch,elastic', 'Distributed search and analytics engine'),
                                                                                 ('kafka', 'Apache Kafka', 'DATABASE', 'kafka,apache kafka,event streaming', 'Distributed event streaming platform'),
                                                                                 ('rabbitmq', 'RabbitMQ', 'DATABASE', 'rabbitmq,amqp,message queue', 'Message broker for async workloads'),

                                                                                 ('linux', 'Linux', 'DEVOPS', 'linux,ubuntu,bash,shell,unix', 'Unix-like OS administration and scripting'),
                                                                                 ('git', 'Git', 'DEVOPS', 'git,github,gitlab,version control', 'Distributed source code version control'),
                                                                                 ('docker', 'Docker', 'DEVOPS', 'docker,containers,containerization,docker compose', 'Application container packaging & runtime'),
                                                                                 ('kubernetes', 'Kubernetes', 'DEVOPS', 'kubernetes,k8s,helm,eks,gke', 'Container orchestration platform'),
                                                                                 ('terraform', 'Terraform', 'DEVOPS', 'terraform,iac,infrastructure as code', 'Declarative cloud infrastructure provisioning'),
                                                                                 ('cicd', 'CI/CD', 'DEVOPS', 'ci/cd,cicd,github actions,jenkins,gitlab ci', 'Automated build, test, and deployment pipelines'),
                                                                                 ('aws', 'AWS', 'CLOUD', 'aws,amazon web services,ec2,s3,lambda', 'Amazon Web Services cloud platform'),
                                                                                 ('gcp', 'Google Cloud (GCP)', 'CLOUD', 'gcp,google cloud,google cloud platform', 'Google Cloud Platform'),
                                                                                 ('azure', 'Microsoft Azure', 'CLOUD', 'azure,microsoft azure', 'Microsoft Azure cloud platform'),

                                                                                 ('machine-learning', 'Machine Learning', 'DATA_AI', 'machine learning,ml,scikit-learn,sklearn', 'Predictive modeling and supervised/unsupervised ML'),
                                                                                 ('deep-learning', 'Deep Learning', 'DATA_AI', 'deep learning,dl,neural networks', 'Multi-layer neural network architectures'),
                                                                                 ('pytorch', 'PyTorch', 'DATA_AI', 'pytorch,torch', 'Python deep learning framework'),
                                                                                 ('tensorflow', 'TensorFlow', 'DATA_AI', 'tensorflow,tf,keras', 'End-to-end machine learning platform'),
                                                                                 ('genai-llm', 'LLMs & GenAI', 'DATA_AI', 'llm,llms,genai,generative ai,gemini,openai,rag,langchain', 'Large language models, RAG & agentic workflows'),
                                                                                 ('pandas', 'Pandas & NumPy', 'DATA_AI', 'pandas,numpy,data analysis', 'Python tabular and numerical data processing'),

                                                                                 ('system-design', 'System Design', 'CONCEPTS', 'system design,architecture,high level design,hld,scalability', 'Scalable distributed architecture design'),
                                                                                 ('dsa', 'Data Structures & Algorithms', 'CONCEPTS', 'dsa,algorithms,data structures,problem solving', 'Algorithmic problem solving & complexity'),
                                                                                 ('security-auth', 'Security & OAuth2', 'CONCEPTS', 'security,oauth,oauth2,jwt,authentication,rbac,appsec', 'Application security, auth & access control');

-- Seed directed weighted ontology edges
-- IMPLIES: knowing source strongly implies target
-- RELATED_TO: transferable sibling skill
-- PREREQUISITE_OF: foundational stepping stone to target
WITH pairs(src, tgt, rel, wt) AS (
    VALUES
        -- Backend & JVM
        ('spring-boot', 'java', 'IMPLIES', 0.90),
        ('spring-boot', 'rest-api', 'IMPLIES', 0.85),
        ('spring-boot', 'hibernate', 'RELATED_TO', 0.80),
        ('hibernate', 'java', 'IMPLIES', 0.85),
        ('hibernate', 'sql', 'IMPLIES', 0.75),
        ('kotlin', 'java', 'RELATED_TO', 0.80),
        ('java', 'spring-boot', 'PREREQUISITE_OF', 0.60),
        ('spring-boot', 'microservices', 'PREREQUISITE_OF', 0.65),
        ('microservices', 'system-design', 'IMPLIES', 0.80),
        ('microservices', 'rest-api', 'IMPLIES', 0.80),
        ('graphql', 'rest-api', 'RELATED_TO', 0.75),

        -- Node & Python Backend
        ('express', 'nodejs', 'IMPLIES', 0.90),
        ('express', 'javascript', 'IMPLIES', 0.85),
        ('express', 'rest-api', 'IMPLIES', 0.80),
        ('nestjs', 'nodejs', 'IMPLIES', 0.90),
        ('nestjs', 'typescript', 'IMPLIES', 0.90),
        ('nestjs', 'express', 'RELATED_TO', 0.75),
        ('nodejs', 'javascript', 'IMPLIES', 0.85),
        ('django', 'python', 'IMPLIES', 0.90),
        ('django', 'rest-api', 'IMPLIES', 0.80),
        ('fastapi', 'python', 'IMPLIES', 0.90),
        ('fastapi', 'rest-api', 'IMPLIES', 0.85),
        ('fastapi', 'django', 'RELATED_TO', 0.75),
        ('go', 'microservices', 'RELATED_TO', 0.65),
        ('rust', 'cpp', 'RELATED_TO', 0.65),

        -- Frontend
        ('typescript', 'javascript', 'IMPLIES', 0.90),
        ('javascript', 'typescript', 'PREREQUISITE_OF', 0.65),
        ('nextjs', 'react', 'IMPLIES', 0.90),
        ('nextjs', 'typescript', 'RELATED_TO', 0.75),
        ('react', 'javascript', 'IMPLIES', 0.85),
        ('react', 'html-css', 'IMPLIES', 0.80),
        ('react', 'nextjs', 'PREREQUISITE_OF', 0.70),
        ('react', 'vue', 'RELATED_TO', 0.70),
        ('react', 'angular', 'RELATED_TO', 0.65),
        ('vue', 'javascript', 'IMPLIES', 0.85),
        ('angular', 'typescript', 'IMPLIES', 0.90),
        ('tailwind', 'html-css', 'IMPLIES', 0.85),
        ('redux', 'react', 'IMPLIES', 0.85),

        -- Databases & Messaging
        ('postgresql', 'sql', 'IMPLIES', 0.90),
        ('mysql', 'sql', 'IMPLIES', 0.90),
        ('sql', 'postgresql', 'PREREQUISITE_OF', 0.70),
        ('sql', 'mysql', 'PREREQUISITE_OF', 0.70),
        ('postgresql', 'mysql', 'RELATED_TO', 0.80),
        ('mongodb', 'postgresql', 'RELATED_TO', 0.50),
        ('redis', 'system-design', 'RELATED_TO', 0.60),
        ('kafka', 'rabbitmq', 'RELATED_TO', 0.70),
        ('kafka', 'microservices', 'RELATED_TO', 0.70),
        ('elasticsearch', 'mongodb', 'RELATED_TO', 0.55),

        -- DevOps & Cloud
        ('kubernetes', 'docker', 'IMPLIES', 0.85),
        ('kubernetes', 'linux', 'IMPLIES', 0.75),
        ('docker', 'kubernetes', 'PREREQUISITE_OF', 0.60),
        ('docker', 'linux', 'IMPLIES', 0.75),
        ('terraform', 'aws', 'RELATED_TO', 0.65),
        ('cicd', 'git', 'IMPLIES', 0.80),
        ('cicd', 'docker', 'RELATED_TO', 0.65),
        ('aws', 'gcp', 'RELATED_TO', 0.75),
        ('aws', 'azure', 'RELATED_TO', 0.75),
        ('gcp', 'azure', 'RELATED_TO', 0.75),

        -- Data & AI
        ('pytorch', 'python', 'IMPLIES', 0.85),
        ('pytorch', 'deep-learning', 'IMPLIES', 0.85),
        ('pytorch', 'tensorflow', 'RELATED_TO', 0.80),
        ('tensorflow', 'python', 'IMPLIES', 0.85),
        ('tensorflow', 'deep-learning', 'IMPLIES', 0.85),
        ('deep-learning', 'machine-learning', 'IMPLIES', 0.90),
        ('machine-learning', 'python', 'IMPLIES', 0.80),
        ('machine-learning', 'pandas', 'IMPLIES', 0.75),
        ('pandas', 'python', 'IMPLIES', 0.85),
        ('genai-llm', 'python', 'RELATED_TO', 0.70),
        ('genai-llm', 'rest-api', 'RELATED_TO', 0.65),

        -- Core Engineering
        ('spring-boot', 'security-auth', 'RELATED_TO', 0.60),
        ('java', 'dsa', 'RELATED_TO', 0.55),
        ('cpp', 'dsa', 'RELATED_TO', 0.65)
)
INSERT INTO skill_edges (source_skill_id, target_skill_id, relation_type, weight)
SELECT s.id, t.id, p.rel, p.wt
FROM pairs p
         JOIN skill_nodes s ON s.slug = p.src
         JOIN skill_nodes t ON t.slug = p.tgt
    ON CONFLICT DO NOTHING;