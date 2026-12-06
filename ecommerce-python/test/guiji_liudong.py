from app.ai.client import get_llm
model = get_llm()
res = model.invoke(input="你是谁？")
print(res)