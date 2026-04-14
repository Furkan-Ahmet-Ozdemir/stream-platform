package auth

import (
	"context"
	"fmt"
	"strings"

	"github.com/golang-jwt/jwt/v5"
	"google.golang.org/grpc"
	"google.golang.org/grpc/codes"
	"google.golang.org/grpc/metadata"
	"google.golang.org/grpc/status"
)

type Claims struct {
	Email  string `json:"sub"`
	Role   string `json:"role"`
	UserID int64  `json:"userId"`
	jwt.RegisteredClaims
}

type contextKey string

const UserContextKey contextKey = "user"

type UserInfo struct {
	Email  string
	Role   string
	UserID int64
}

func UnaryAuthInterceptor(secret string) grpc.UnaryServerInterceptor {
	publicMethods := map[string]bool{}

	return func(ctx context.Context, req interface{}, info *grpc.UnaryServerInfo, handler grpc.UnaryHandler) (interface{}, error) {
		if publicMethods[info.FullMethod] {
			return handler(ctx, req)
		}

		userInfo, err := extractUserFromContext(ctx, secret)
		if err != nil {
			return nil, err
		}

		ctx = context.WithValue(ctx, UserContextKey, userInfo)
		return handler(ctx, req)
	}
}

func StreamAuthInterceptor(secret string) grpc.StreamServerInterceptor {
	return func(srv interface{}, ss grpc.ServerStream, info *grpc.StreamServerInfo, handler grpc.StreamHandler) error {
		userInfo, err := extractUserFromContext(ss.Context(), secret)
		if err != nil {
			return err
		}

		wrapped := &wrappedStream{
			ServerStream: ss,
			ctx:          context.WithValue(ss.Context(), UserContextKey, userInfo),
		}
		return handler(srv, wrapped)
	}
}

func extractUserFromContext(ctx context.Context, secret string) (*UserInfo, error) {
	md, ok := metadata.FromIncomingContext(ctx)
	if !ok {
		return nil, status.Error(codes.Unauthenticated, "missing metadata")
	}

	authHeader := md.Get("authorization")
	if len(authHeader) == 0 {
		return nil, status.Error(codes.Unauthenticated, "missing authorization header")
	}

	tokenStr := strings.TrimPrefix(authHeader[0], "Bearer ")
	if tokenStr == authHeader[0] {
		return nil, status.Error(codes.Unauthenticated, "invalid authorization format")
	}

	claims := &Claims{}
	token, err := jwt.ParseWithClaims(tokenStr, claims, func(token *jwt.Token) (interface{}, error) {
		if _, ok := token.Method.(*jwt.SigningMethodHMAC); !ok {
			return nil, fmt.Errorf("unexpected signing method: %v", token.Header["alg"])
		}
		return []byte(secret), nil
	})

	if err != nil || !token.Valid {
		return nil, status.Error(codes.Unauthenticated, "invalid or expired token")
	}

	return &UserInfo{
		Email:  claims.Email,
		Role:   claims.Role,
		UserID: claims.UserID,
	}, nil
}

func RequireRole(ctx context.Context, roles ...string) error {
	userInfo, ok := ctx.Value(UserContextKey).(*UserInfo)
	if !ok {
		return status.Error(codes.Unauthenticated, "user not authenticated")
	}

	for _, role := range roles {
		if userInfo.Role == role {
			return nil
		}
	}

	return status.Errorf(codes.PermissionDenied, "required role: %v", roles)
}

func GetUser(ctx context.Context) *UserInfo {
	userInfo, _ := ctx.Value(UserContextKey).(*UserInfo)
	return userInfo
}

type wrappedStream struct {
	grpc.ServerStream
	ctx context.Context
}

func (w *wrappedStream) Context() context.Context {
	return w.ctx
}
