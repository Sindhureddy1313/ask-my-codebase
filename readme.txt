Steps to run:
open command prompt and run below commands
1.docker compose up -d
-- This will birng up docker containers(pgvector + Ollama)
2. docker ps
3.docker exec ask-my-codebase-ollama ollama pull nomic-embed-text
4. docker exec ask-my-codebase-ollama ollama list

--Both commands pull the embedding model into ollama
5. Add your api key in app.yml and then run springboot app
6. curl http://localhost:8080/actuator/health
--health

7. curl -X POST http://localhost:8080/api/ingest \
     -H "Content-Type: application/json" \
     -m 300 \
     -d '{"path":"/Users/rakeshvelamala/Downloads/ask-my-codebase"}'
Expected output : {"filesIndexed":23,"chunksCreated":143,"elapsedMillis":54983}

--Ingest a code folder

8. curl -X POST http://localhost:8080/api/ask \
     -H "Content-Type: application/json" \
     -m 300 \
     -d '{"question":"How does the ingestion service chunk files?"}'

--Ask a question

To check the table created in postgres please follow these steps:
1. open terminal and run below commands
2. docker exec -it ask-my-codebase-pgvector psql -U rag -d ragdb
3. You'll see the prompt change to:
ragdb=#
You are now inside Postgres, talking to it directly
4. run Select count(*) from vector_store;
5. select id, LEFT(content,100) as PREVIEW, metadata from vector_store limit 3;
this shows you 3 actual chunks with their source file metadata
6. \d vector_store
shows the table schema
7. to exit psql: \q or press cntrl+d

--cleanup commands

clear just the vector(keeps the ollama model)

docker compose down
docker volume rm ask-my-codebase_pgvector_data
docker compose up -d

clear everything including ollama model
docker compose down -v

remove ollama image too
docker rmi ollama/ollama:latest

remove pg vector image
docker rmi pgvector/pgvector:pg16

END TO END FLOW:

springbootApp(controllers, services)  <----> ollama(localhost)(nomic-embed-text)  pgvector(Docker)(vector_store table)
      |                                                                               ^|
      |                                                                                |
      --> Gemini/Open_aI   <---------------only called for final ans--------------------



1. when ingest is done, it goes to ingestController(receives the json and calls ingestionService)
2. ingestionService walks the folder and keeps only files with specified extensions and <256kb.
3. A custom char-based chunker breaks long files into ~2000-character chunks with 200-character overlap
4. Each chunk carries metadata 'source' = "java class under the path" and 'chunk_index'
ex: lets say we have RagService. a long service becomes 6 chunks all tagged with same source file - overlap ensures no context is lost at chunk boundaries

5. VectorStore.add(chunks) is called. Spring AI automatically:
sends each chunks text to ollama at 'https://localhost:11432/api/embeddings'
receives a list of 768 numbers( the embedding) per chunk
insert rows into vector_store table in pgvector - each row stores content, metadata and 768 dim vector 768 column based indexed with HNSW/ cosine distance

6. Response comes back to you:
Expected json output : {"filesIndexed":23,"chunksCreated":143,"elapsedMillis":54983}


id(uuid)   content(truncated)             metadata.source    embedding(first 5 of 768)
'ab12'     'public class USerService {}'   UserService.java    '[0.082,-0.314,0.196,....]'


7. curl -X POST http://localhost:8080/api/ask \
        -H "Content-Type: application/json" \
        -m 300 \
        -d '{"question":"How does the ingestion service chunk files?"}'

 when this comes, askcontroller receives the json and calls ragService
 8. Embed the  question- Spring AI sends the question to Ollama and gets a single 768 dim vector back.
 9. vectorStore.similaritySearch(..(topK(5))) runs this sql under the hood in pgvector
 select id, content,metadata, 1-(embedding <=> :queryVector) As score
 from vector_store order by embedding <=> :queryvector limit 5;

 returns 5 chunks closest in 768-dim space to the question

 10. Build a grounded prompt- 'RagService' stuffs those 5 chunks to a template
 11. ChatClient.prompt(..).call().content() -- sends that prompt to gemini/openAi
 12. response comes back to you :
        json

    {
       "answer": "The user's email........",
       "sources": [
       "UserService.java",
       "emailValidator.java"
       ]
       }

 generate embeddings-- locahost; 11434
 pgvector insert-- localhost: 5432


 Embedding: A list of no. that rep's the meaning of some text. texts with similar meaning have numerically close embeddings.
 Vector DB: a db that can find the closest embeddings to a given query embedding in ms even with millions of rows
 pgvector: a postgres extension that turns vanilla postgres into vector db
 hnsw: index algo pgvector uses for fast approx-nearest-neighbour search
 cosine distance: the math used to measure how close two embeddings are
 chunks: splitting long docs to small pieces so each piece fits in embeddings model input window
 grounding: forching llm to answer using only the retreived chunks, not pretraining memory, prevent hallucination

