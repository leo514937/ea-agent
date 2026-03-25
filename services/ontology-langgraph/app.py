import json
from typing import Any, Dict, Generator

from fastapi import FastAPI, HTTPException
from fastapi.responses import StreamingResponse

from graph import (
    ExtractionStageError,
    build_graph,
    node_arbitrator,
    node_build_response,
    node_l1_l0,
    node_l3_l2,
)
from schemas import ExtractionRequest, GraphState

app = FastAPI(title="Ontology LangGraph Sidecar")
_graph = build_graph()


def _runtime_config(params: Dict[str, Any]) -> Dict[str, Any]:
    if not isinstance(params, dict):
        return {}
    runtime = params.get("runtimeConfig")
    if isinstance(runtime, dict):
        return runtime
    return {}


def _error_payload(exc: Exception, stage: str | None = None) -> Dict[str, Any]:
    payload: Dict[str, Any] = {
        "message": str(exc),
        "errorType": type(exc).__name__,
    }
    if isinstance(exc, ExtractionStageError):
        payload.update(exc.to_dict())
    elif stage:
        payload["stage"] = stage
    return payload


@app.get("/health")
def health():
    return {"status": "ok"}


@app.post("/extract")
def extract(req: ExtractionRequest):
    try:
        state = GraphState(content=req.content, runtime_config=_runtime_config(req.params))
        result = _graph.invoke(state)
        response_obj = getattr(result, "response", None)
        if response_obj is None and isinstance(result, dict):
            response_obj = result.get("response")
        if response_obj is None:
            raise RuntimeError("No extraction response generated")
        if hasattr(response_obj, "model_dump"):
            return response_obj.model_dump()
        if isinstance(response_obj, dict):
            return response_obj
        return response_obj
    except Exception as exc:
        raise HTTPException(status_code=502, detail=_error_payload(exc)) from exc


def _sse_event(event: str, data: str | dict) -> str:
    if isinstance(data, str):
        return f"event: {event}\ndata: {data}\n\n"
    return f"event: {event}\ndata: {json.dumps(data, ensure_ascii=False)}\n\n"


@app.post("/extract/stream")
def extract_stream(req: ExtractionRequest):
    def generator() -> Generator[str, None, None]:
        state = GraphState(content=req.content, runtime_config=_runtime_config(req.params))
        try:
            yield _sse_event("message", "Starting L3/L2 extraction...")
            state = node_l3_l2(state)
            yield _sse_event("stage", {"stage": "L3_L2", "payload": state.l3l2})
            yield _sse_event("message", "L3/L2 extraction completed")

            yield _sse_event("message", "Starting L1/L0 extraction...")
            state = node_l1_l0(state)
            yield _sse_event("stage", {"stage": "L1_L0", "payload": state.l1l0})
            yield _sse_event("message", "L1/L0 extraction completed")

            yield _sse_event("message", "Starting arbitration...")
            state = node_arbitrator(state)
            yield _sse_event("stage", {"stage": "ARBITRATOR", "payload": state.arbitration})
            yield _sse_event("message", "Arbitration completed")

            state = node_build_response(state)
            if state.response is None:
                raise RuntimeError("No extraction response generated")
            yield _sse_event("final", state.response.model_dump())
        except Exception as exc:
            yield _sse_event("error", _error_payload(exc))

    return StreamingResponse(generator(), media_type="text/event-stream")
