from langchain_ollama import OllamaLLM
model = OllamaLLM(model="qwen3:4b")
res = model.stream(input="什么是流式输出？")
for chunk in res:
    print(chunk ,end="", flush=True)
