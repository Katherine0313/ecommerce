from langchain_ollama import OllamaLLM
model = OllamaLLM(model="qwen3:4b")
res = model.invoke(input="什么是流式输出？")
print(res)