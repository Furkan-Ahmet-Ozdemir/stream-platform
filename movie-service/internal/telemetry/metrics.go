package telemetry

import (
	"net/http"
	"os"

	"github.com/prometheus/client_golang/prometheus"
	"github.com/prometheus/client_golang/prometheus/promhttp"
)

var (
	VideoUploadsTotal = prometheus.NewCounter(prometheus.CounterOpts{
		Name: "video_uploads_total",
		Help: "Total video uploads",
	})

	TranscodingDuration = prometheus.NewHistogramVec(prometheus.HistogramOpts{
		Name:    "transcoding_duration_seconds",
		Help:    "Video transcoding duration in seconds",
		Buckets: prometheus.ExponentialBuckets(10, 2, 8),
	}, []string{"quality", "status"})

	ActiveStreamsTotal = prometheus.NewGauge(prometheus.GaugeOpts{
		Name: "active_streams_total",
		Help: "Currently active video streams",
	})

	GrpcRequestsTotal = prometheus.NewCounterVec(prometheus.CounterOpts{
		Name: "grpc_requests_total",
		Help: "Total gRPC requests",
	}, []string{"method", "status"})

	GrpcRequestDuration = prometheus.NewHistogramVec(prometheus.HistogramOpts{
		Name:    "grpc_request_duration_seconds",
		Help:    "gRPC request duration in seconds",
		Buckets: prometheus.DefBuckets,
	}, []string{"method"})
)

func init() {
	prometheus.MustRegister(VideoUploadsTotal)
	prometheus.MustRegister(TranscodingDuration)
	prometheus.MustRegister(ActiveStreamsTotal)
	prometheus.MustRegister(GrpcRequestsTotal)
	prometheus.MustRegister(GrpcRequestDuration)
}

func StartMetricsServer() {
	port := os.Getenv("METRICS_PORT")
	if port == "" {
		port = "9090"
	}
	http.Handle("/metrics", promhttp.Handler())
	go http.ListenAndServe(":"+port, nil)
}
