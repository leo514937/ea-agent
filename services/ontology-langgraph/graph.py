import json
import os
import re
import uuid
from typing import Any, Dict, List

import httpx
from langgraph.graph import END, StateGraph

from schemas import ExtractionResponse, GraphState, OntologyEdge, OntologyNode

DEFAULT_CHAT_MODEL = "gpt-4.1-mini"


class ExtractionStageError(RuntimeError):
    """Error type for stage-specific extraction failures."""

    def __init__(self, stage: str, message: str, cause: Exception | None = None):
        super().__init__(f"[{stage}] {message}")
        self.stage = stage
        self.stage_message = message
        self.cause = str(cause) if cause else None

    def to_dict(self) -> Dict[str, Any]:
        data: Dict[str, Any] = {
            "stage": self.stage,
            "message": self.stage_message,
        }
        if self.cause:
            data["cause"] = self.cause
        return data


def _runtime_value(state: GraphState, key: str, default: str | None = None) -> str | None:
    value = state.runtime_config.get(key) if isinstance(state.runtime_config, dict) else None
    if isinstance(value, str) and value.strip():
        return value.strip()
    return default


def _openai_api_key(state: GraphState) -> str | None:
    return _runtime_value(state, "openaiApiKey", os.getenv("OPENAI_API_KEY"))


def _normalize_base_url(raw_url: str) -> str:
    normalized = raw_url.strip().rstrip("/")
    if "openrouter.ai/v1" in normalized and "openrouter.ai/api/v1" not in normalized:
        normalized = normalized.replace("openrouter.ai/v1", "openrouter.ai/api/v1")
    return normalized


def _openai_base_url(state: GraphState) -> str:
    configured = _runtime_value(state, "openaiBaseUrl", os.getenv("OPENAI_BASE_URL", "https://api.openai.com/v1"))
    return _normalize_base_url(configured or "https://api.openai.com/v1")


def _has_openai_key(state: GraphState) -> bool:
    api_key = _openai_api_key(state)
    return api_key is not None and api_key != ""


def _should_skip_extraction(content: str) -> bool:
    text = (content or "").strip()
    if not text:
        return True

    compact = re.sub(r"\s+", "", text).lower()
    greeting_tokens = {"你好", "您好", "hi", "hello", "hey", "在吗", "test", "测试", "ok", "1", "123"}
    if compact in greeting_tokens:
        return True

    domain_hints = {
        "系统", "模块", "接口", "协议", "需求", "约束", "架构", "本体", "agent", "service",
        "database", "latency", "throughput", "reliability", "safety"
    }
    return len(compact) <= 8 and not any(hint in compact for hint in domain_hints)


def _chat_completions_url(base_url: str) -> str:
    normalized = base_url.rstrip("/")
    if normalized.endswith("/chat/completions"):
        return normalized
    if normalized.endswith("/v1"):
        return f"{normalized}/chat/completions"
    return f"{normalized}/v1/chat/completions"


def _extract_choice_text(payload: Dict[str, Any]) -> str:
    choices = payload.get("choices")
    if isinstance(choices, list) and choices:
        message = choices[0].get("message") if isinstance(choices[0], dict) else None
        if isinstance(message, dict):
            content = message.get("content")
            if isinstance(content, str):
                return content
            if isinstance(content, list):
                parts: List[str] = []
                for item in content:
                    if isinstance(item, dict):
                        text = item.get("text")
                        if text is not None:
                            parts.append(str(text))
                if parts:
                    return "".join(parts)
    raise ValueError(f"Invalid LLM response payload: {payload}")


def _invoke_llm_text(state: GraphState, model_name: str, prompt: str, stage: str) -> str:
    api_key = _openai_api_key(state)
    if not api_key:
        raise ExtractionStageError(stage, "OPENAI_API_KEY is missing or blank")

    url = _chat_completions_url(_openai_base_url(state))
    body = {
        "model": model_name,
        "messages": [{"role": "user", "content": prompt}],
        "temperature": 0.2,
    }
    headers = {
        "Authorization": f"Bearer {api_key}",
        "Content-Type": "application/json",
    }
    try:
        with httpx.Client(timeout=60) as client:
            resp = client.post(url, json=body, headers=headers)
            raw_text = resp.text
            if resp.status_code >= 400:
                raise RuntimeError(f"HTTP {resp.status_code}: {raw_text}")
            try:
                payload = resp.json()
            except Exception as json_exc:
                raise RuntimeError(f"Invalid JSON response: {raw_text}") from json_exc
            return _extract_choice_text(payload)
    except Exception as exc:
        raise ExtractionStageError(stage, "LLM invocation failed", exc) from exc


def _parse_json_payload(stage: str, text: str) -> Dict[str, Any]:
    payload = text.strip()
    if payload.startswith("```"):
        payload = payload.strip("`")
        if payload.lower().startswith("json"):
            payload = payload[4:].strip()
    try:
        return json.loads(payload)
    except Exception as exc:
        raise ExtractionStageError(stage, f"LLM response is not valid JSON: {text}", exc) from exc


def node_l3_l2(state: GraphState) -> GraphState:
    if _should_skip_extraction(state.content):
        state.l3l2 = {"l3_entities": [], "l2_modules": [], "connections": []}
        return state

    if not _has_openai_key(state):
        raise ExtractionStageError("L3_L2", "OPENAI_API_KEY is missing or blank")

    prompt = (
        "You are a strict systems architect. Extract L3 entities and L2 modules from the text.\n"
        "If text is greeting/chitchat/noise or lacks technical semantics, return empty arrays.\n"
        "Return JSON only with this schema: "
        '{"l3_entities":[{"id":"...","name":"...","labels":["..."]}],'
        '"l2_modules":[{"id":"...","name":"..."}],'
        '"connections":[{"from":"...","to":"...","type":"..."}]}.\n\n'
        f"Text:\n{state.content}"
    )
    model_name = _runtime_value(state, "l3l2Model", os.getenv("L3L2_MODEL", DEFAULT_CHAT_MODEL))
    text = _invoke_llm_text(state, model_name, prompt, "L3_L2")
    state.l3l2 = _parse_json_payload("L3_L2", text)
    return state


def node_rag(state: GraphState) -> GraphState:
    base_url = os.getenv("JAVA_API_BASE_URL", "http://localhost:8123/api")
    query = " ".join([e.get("name", "") for e in state.l3l2.get("l3_entities", [])])
    try:
        with httpx.Client(timeout=10) as client:
            resp = client.post(f"{base_url}/ontology/rag/search", json={"query": query, "topK": 6})
            if resp.status_code == 200:
                data = resp.json()
                state.rag_context = data.get("chunks", [])
    except Exception:
        state.rag_context = []
    return state


def node_l1_l0(state: GraphState) -> GraphState:
    if _should_skip_extraction(state.content):
        state.l1l0 = {"l1_requirements": [], "l0_constraints": [], "relations": []}
        return state

    if not _has_openai_key(state):
        raise ExtractionStageError("L1_L0", "OPENAI_API_KEY is missing or blank")

    prompt = (
        "Based on extracted L3/L2 entities and retrieved context, extract L1 requirements and L0 constraints.\n"
        "If input is insufficient or non-technical, return empty arrays.\n"
        "Return JSON only with this schema: "
        '{"l1_requirements":[{"id":"...","name":"..."}],'
        '"l0_constraints":[{"id":"...","name":"...","unit":"...","value":0}],'
        '"relations":[{"from":"...","to":"...","type":"..."}]}.\n\n'
        f"L3/L2:\n{json.dumps(state.l3l2, ensure_ascii=False)}\n\n"
        f"Context:\n{json.dumps(state.rag_context, ensure_ascii=False)}"
    )
    model_name = _runtime_value(state, "l1l0Model", os.getenv("L1L0_MODEL", DEFAULT_CHAT_MODEL))
    text = _invoke_llm_text(state, model_name, prompt, "L1_L0")
    state.l1l0 = _parse_json_payload("L1_L0", text)
    return state


def node_arbitrator(state: GraphState) -> GraphState:
    base_url = os.getenv("JAVA_API_BASE_URL", "http://localhost:8123/api")
    issues: List[str] = []
    try:
        constraints = state.l1l0.get("l0_constraints", [])
        if constraints:
            with httpx.Client(timeout=10) as client:
                resp = client.post(f"{base_url}/ontology/arbitrator/physics-check", json={"constraints": constraints[0]})
                if resp.status_code == 200:
                    data = resp.json()
                    if not data.get("passed", True):
                        issues.extend(data.get("issues", []))
    except Exception as exc:
        issues.append(f"Physics check failed: {exc}")

    state.arbitration = {"issues": issues}
    return state


def node_build_response(state: GraphState) -> GraphState:
    nodes: List[OntologyNode] = []
    edges: List[OntologyEdge] = []

    for entity in state.l3l2.get("l3_entities", []):
        nodes.append(
            OntologyNode(
                id=entity.get("id", f"L3-{uuid.uuid4().hex[:8]}"),
                level="L3",
                labels=entity.get("labels", []),
                name=entity.get("name", ""),
                attributes=entity,
                chunkId=None,
            )
        )

    for module in state.l3l2.get("l2_modules", []):
        nodes.append(
            OntologyNode(
                id=module.get("id", f"L2-{uuid.uuid4().hex[:8]}"),
                level="L2",
                labels=["Module"],
                name=module.get("name", ""),
                attributes=module,
                chunkId=None,
            )
        )

    for requirement in state.l1l0.get("l1_requirements", []):
        nodes.append(
            OntologyNode(
                id=requirement.get("id", f"L1-{uuid.uuid4().hex[:8]}"),
                level="L1",
                labels=["Requirement"],
                name=requirement.get("name", ""),
                attributes=requirement,
                chunkId=None,
            )
        )

    for constraint in state.l1l0.get("l0_constraints", []):
        nodes.append(
            OntologyNode(
                id=constraint.get("id", f"L0-{uuid.uuid4().hex[:8]}"),
                level="L0",
                labels=["Constraint"],
                name=constraint.get("name", ""),
                attributes=constraint,
                chunkId=None,
            )
        )

    for relation in state.l3l2.get("connections", []):
        edges.append(
            OntologyEdge(
                id=f"E-{uuid.uuid4().hex[:8]}",
                type=relation.get("type", "CONNECTS_TO"),
                fromId=relation.get("from"),
                toId=relation.get("to"),
                properties=relation,
            )
        )

    for relation in state.l1l0.get("relations", []):
        edges.append(
            OntologyEdge(
                id=f"E-{uuid.uuid4().hex[:8]}",
                type=relation.get("type", "IMPLEMENTS"),
                fromId=relation.get("from"),
                toId=relation.get("to"),
                properties=relation,
            )
        )

    state.response = ExtractionResponse(
        nodes=nodes,
        edges=edges,
        arbitration=state.arbitration,
        raw={"l3l2": state.l3l2, "l1l0": state.l1l0},
    )
    return state


def build_graph():
    graph = StateGraph(GraphState)
    graph.add_node("extract_l3l2", node_l3_l2)
    graph.add_node("extract_l1_l0", node_l1_l0)
    graph.add_node("arbitrate", node_arbitrator)
    graph.add_node("build_response", node_build_response)

    graph.set_entry_point("extract_l3l2")
    graph.add_edge("extract_l3l2", "extract_l1_l0")
    graph.add_edge("extract_l1_l0", "arbitrate")
    graph.add_edge("arbitrate", "build_response")
    graph.add_edge("build_response", END)

    return graph.compile()
