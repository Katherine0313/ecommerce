import asyncio
import time

from fastapi import FastAPI

app = FastAPI()


@app.get("/sync")
def func_sync():
    start = time.time()
    for i in range(10):
        time.sleep(1)
    end = time.time()
    return {"time": f"{end - start:.2f}s"}


@app.get("/async")
async def func_async():
    start = time.time()
    tasks = [asyncio.sleep(1) for i in range(10)]
    await asyncio.gather(*tasks)
    end = time.time()
    return {"time": f"{end - start:.2f}s"}


if __name__ == "__main__":
    import uvicorn

    uvicorn.run(app, port=8001)
