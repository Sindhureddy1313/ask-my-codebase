package com.askmycodebase.service;

import com.askmycodebase.dto.AskResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RagService{

    private static final int TOP_K = 5;

    private static final String PROMPT_TEMPLATE = """
            You are an expert software engineer answering questions about a codebase.
            use ONLY the context below to answer. If the context does not contain
            enough information, reply exactly: "I dont know based on the provided code."
            Always reference the source file paths you used.
            
            --- CONTEXT START ---
            {context}
            --- CONTEXT END ---
            
            Question: {question}
            
            Answer: 
            """;

    private final ChatClient.Builder chatClientBuilder;
    private  final VectorStore vectorStore;

    public AskResponse ask(String question){
        log.debug("Question: {}", question);

        List<Document> hits = vectorStore.similaritySearch(SearchRequest.builder().query(question).topK(TOP_K).build());
        log.debug("Retrived {} chunks from vector store", hits.size());

        if(hits.isEmpty()){
            return new AskResponse(
                    "I dont know based on the provided code.The vectore store is empty - " +
                            "did you call POST /api/ingest first?", List.of()
            );
        }

        String context = hits.stream()
                .map(d -> "//File :" + d.getMetadata().get("source") + "\n" + d.getText())
                .collect(Collectors.joining("\n\n---\n\n"));

        String answer = chatClientBuilder.build()
                .prompt()
                .user(u -> u.text(PROMPT_TEMPLATE)
                        .param("context", context)
                        .param("question", question))
                .call()
                .content();

        List<String> sources = hits.stream()
                .map(d -> (String) d.getMetadata().get("source"))
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        return new AskResponse(answer, sources);

    }
}
