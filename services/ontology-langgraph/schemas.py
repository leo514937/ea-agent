from typing import Any, Dict, List, Optional

from pydantic import BaseModel, Field, field_validator


class OntologyNode(BaseModel):
    """Ontology node."""

    id: str
    level: str
    labels: List[str] = Field(default_factory=list)
    name: str
    attributes: Dict[str, Any] = Field(default_factory=dict)
    chunkId: Optional[str] = None


class OntologyEdge(BaseModel):
    """Ontology edge."""

    id: str
    type: str
    fromId: str
    toId: str
    properties: Dict[str, Any] = Field(default_factory=dict)


class ExtractionRequest(BaseModel):
    """Extraction request."""

    content: str
    documentId: Optional[str] = None
    params: Dict[str, Any] = Field(default_factory=dict)

    @field_validator("params", mode="before")
    @classmethod
    def normalize_params(cls, value: Any) -> Dict[str, Any]:
        if value is None:
            return {}
        return value


class ExtractionResponse(BaseModel):
    """Extraction response."""

    nodes: List[OntologyNode]
    edges: List[OntologyEdge]
    arbitration: Dict[str, Any] = Field(default_factory=dict)
    raw: Dict[str, Any] = Field(default_factory=dict)


class RagSearchResponse(BaseModel):
    """RAG search response."""

    chunks: List[Dict[str, Any]]


class GraphState(BaseModel):
    """LangGraph pipeline state."""

    content: str
    runtime_config: Dict[str, Any] = Field(default_factory=dict)
    l3l2: Dict[str, Any] = Field(default_factory=dict)
    rag_context: List[Dict[str, Any]] = Field(default_factory=list)
    l1l0: Dict[str, Any] = Field(default_factory=dict)
    arbitration: Dict[str, Any] = Field(default_factory=dict)
    response: Optional[ExtractionResponse] = None
