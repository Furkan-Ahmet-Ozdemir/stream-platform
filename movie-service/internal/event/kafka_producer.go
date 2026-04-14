package event

import (
	"encoding/json"
	"log"
	"time"
)

type Event struct {
	Type      string `json:"type"`
	MovieID   string `json:"movieId"`
	Status    string `json:"status,omitempty"`
	Message   string `json:"message,omitempty"`
	Timestamp int64  `json:"timestamp"`
}

type Producer interface {
	Publish(topic string, key string, event Event)
	Close()
}

type LogProducer struct{}

func NewLogProducer() *LogProducer {
	return &LogProducer{}
}

func (p *LogProducer) Publish(topic string, key string, event Event) {
	event.Timestamp = time.Now().UnixMilli()
	data, _ := json.Marshal(event)
	log.Printf("[KAFKA] topic=%s key=%s payload=%s", topic, key, string(data))
}

func (p *LogProducer) Close() {}

const (
	TopicVideoUploaded   = "video.uploaded"
	TopicVideoTranscoded = "video.transcoded"
	TopicVideoFailed     = "video.failed"
)

func PublishVideoTranscoded(producer Producer, movieID string) {
	producer.Publish(TopicVideoTranscoded, movieID, Event{
		Type:    "video.transcoded",
		MovieID: movieID,
		Status:  "ready",
	})
}

func PublishVideoFailed(producer Producer, movieID, message string) {
	producer.Publish(TopicVideoFailed, movieID, Event{
		Type:    "video.failed",
		MovieID: movieID,
		Status:  "failed",
		Message: message,
	})
}

func PublishVideoUploaded(producer Producer, movieID string) {
	producer.Publish(TopicVideoUploaded, movieID, Event{
		Type:    "video.uploaded",
		MovieID: movieID,
		Status:  "processing",
	})
}
