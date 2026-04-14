package model

import "time"

type Movie struct {
	ID          string    `json:"id"`
	Title       string    `json:"title"`
	Description string    `json:"description"`
	Genre       string    `json:"genre"`
	ReleaseYear int32     `json:"release_year"`
	Status      string    `json:"status"` // pending, processing, ready, failed
	CreatedAt   time.Time `json:"created_at"`
	UpdatedAt   time.Time `json:"updated_at"`
}

type Quality struct {
	Name       string // 360p, 480p, 720p, 1080p, 4k
	Width      int
	Height     int
	VideoBitrate string
	AudioBitrate string
}

var Qualities = []Quality{
	{Name: "360p", Width: 640, Height: 360, VideoBitrate: "800k", AudioBitrate: "96k"},
	{Name: "480p", Width: 854, Height: 480, VideoBitrate: "1400k", AudioBitrate: "128k"},
	{Name: "720p", Width: 1280, Height: 720, VideoBitrate: "2800k", AudioBitrate: "128k"},
	{Name: "1080p", Width: 1920, Height: 1080, VideoBitrate: "5000k", AudioBitrate: "192k"},
	{Name: "4k", Width: 3840, Height: 2160, VideoBitrate: "14000k", AudioBitrate: "192k"},
}