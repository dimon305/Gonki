#include <SDL.h>

#include <algorithm>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <cstdlib>
#include <string>
#include <unordered_map>
#include <vector>

namespace {

constexpr int kLogicalW = 1280;
constexpr int kLogicalH = 720;
constexpr int kRoadW = 560;
constexpr int kLaneCount = 3;
constexpr int kLaneW = kRoadW / kLaneCount;
constexpr int kRoadX = (kLogicalW - kRoadW) / 2;
constexpr int kCarW = 74;
constexpr int kCarH = 132;
constexpr float kBaseSpeed = 340.0f;
constexpr float kMaxSpeed = 1100.0f;
constexpr float kPlayerY = kLogicalH - 190.0f;

struct EnemyCar {
    float x = 0.0f;
    float y = 0.0f;
    int lane = 0;
};

struct Palette {
    SDL_Color grass{46, 125, 50, 255};
    SDL_Color asphalt{55, 55, 60, 255};
    SDL_Color edge{236, 236, 236, 255};
    SDL_Color dash{240, 240, 240, 255};
    SDL_Color playerBody{0, 122, 255, 255};
    SDL_Color playerRoof{214, 235, 255, 255};
    SDL_Color enemyBody{229, 57, 53, 255};
    SDL_Color enemyRoof{255, 205, 210, 255};
    SDL_Color cab{33, 33, 33, 255};
    SDL_Color white{255, 255, 255, 255};
    SDL_Color black{0, 0, 0, 255};
    SDL_Color dim{255, 255, 255, 160};
};

const Palette kPalette{};

int laneCenterX(int lane) {
    return kRoadX + lane * kLaneW + kLaneW / 2;
}

const std::unordered_map<char, const char*>& font3x5() {
    static const std::unordered_map<char, const char*> font = {
        {'0', "111101101101111"},
        {'1', "010110010010111"},
        {'2', "111001111100111"},
        {'3', "111001111001111"},
        {'4', "101101111001001"},
        {'5', "111100111001111"},
        {'6', "111100111101111"},
        {'7', "111001001010010"},
        {'8', "111101111101111"},
        {'9', "111101111001111"},
        {'A', "010101111101101"},
        {'B', "110101110101110"},
        {'C', "011100100100011"},
        {'D', "110101101101110"},
        {'E', "111100110100111"},
        {'G', "011100101101011"},
        {'H', "101101111101101"},
        {'I', "111010010010111"},
        {'M', "101111111101101"},
        {'N', "101111111111101"},
        {'O', "010101101101010"},
        {'P', "111101111100100"},
        {'R', "110101110101101"},
        {'S', "011100010001110"},
        {'T', "111010010010010"},
        {'V', "101101101101010"},
        {'W', "101101111111101"},
        {'Y', "101101010010010"},
        {' ', "000000000000000"},
    };
    return font;
}

void drawGlyph(SDL_Renderer* renderer, char ch, int x, int y, int scale, const SDL_Color& color) {
    const auto& font = font3x5();
    auto it = font.find(ch);
    if (it == font.end()) return;
    const char* bits = it->second;
    SDL_SetRenderDrawColor(renderer, color.r, color.g, color.b, color.a);
    for (int row = 0; row < 5; ++row) {
        for (int col = 0; col < 3; ++col) {
            if (bits[row * 3 + col] == '1') {
                SDL_Rect px{x + col * scale, y + row * scale, scale, scale};
                SDL_RenderFillRect(renderer, &px);
            }
        }
    }
}

void drawText(SDL_Renderer* renderer, const std::string& text, int centerX, int y, int scale,
              const SDL_Color& color) {
    const int glyphW = 3 * scale + scale;
    int startX = centerX - static_cast<int>(text.size() * glyphW - scale) / 2;
    int x = startX;
    for (char ch : text) {
        drawGlyph(renderer, ch, x, y, scale, color);
        x += glyphW;
    }
}

void drawCar(SDL_Renderer* renderer, float cx, float cy, const SDL_Color& body,
             const SDL_Color& roof) {
    const int x = static_cast<int>(cx) - kCarW / 2;
    const int y = static_cast<int>(cy) - kCarH / 2;

    SDL_SetRenderDrawColor(renderer, kPalette.cab.r, kPalette.cab.g, kPalette.cab.b,
                           kPalette.cab.a);
    SDL_Rect wheelL{x + 4, y + 14, 12, 34};
    SDL_Rect wheelR{x + kCarW - 16, y + 14, 12, 34};
    SDL_Rect wheelBL{x + 4, y + kCarH - 48, 12, 34};
    SDL_Rect wheelBR{x + kCarW - 16, y + kCarH - 48, 12, 34};
    SDL_RenderFillRect(renderer, &wheelL);
    SDL_RenderFillRect(renderer, &wheelR);
    SDL_RenderFillRect(renderer, &wheelBL);
    SDL_RenderFillRect(renderer, &wheelBR);

    SDL_SetRenderDrawColor(renderer, body.r, body.g, body.b, body.a);
    SDL_Rect carBody{x, y, kCarW, kCarH};
    SDL_RenderFillRect(renderer, &carBody);

    SDL_SetRenderDrawColor(renderer, roof.r, roof.g, roof.b, roof.a);
    SDL_Rect roofRect{x + 12, y + 30, kCarW - 24, 52};
    SDL_RenderFillRect(renderer, &roofRect);

    SDL_SetRenderDrawColor(renderer, kPalette.white.r, kPalette.white.g, kPalette.white.b,
                           kPalette.white.a);
    SDL_Rect lampL{x + 8, y + 4, 14, 8};
    SDL_Rect lampR{x + kCarW - 22, y + 4, 14, 8};
    SDL_RenderFillRect(renderer, &lampL);
    SDL_RenderFillRect(renderer, &lampR);

    SDL_SetRenderDrawColor(renderer, 255, 213, 79, 255);
    SDL_Rect tailL{x + 8, y + kCarH - 12, 14, 8};
    SDL_Rect tailR{x + kCarW - 22, y + kCarH - 12, 14, 8};
    SDL_RenderFillRect(renderer, &tailL);
    SDL_RenderFillRect(renderer, &tailR);
}

bool intersects(float ax, float ay, float bx, float by, float shrink) {
    const float aw = static_cast<float>(kCarW) - shrink;
    const float ah = static_cast<float>(kCarH) - shrink;
    return std::fabs(ax - bx) < aw / 2.0f && std::fabs(ay - by) < ah / 2.0f;
}

float loadBestScore() {
    char* base = SDL_GetPrefPath("dimon", "CarGame");
    if (base == nullptr) return 0.0f;
    const std::string path = std::string(base) + "best.txt";
    SDL_free(base);
    FILE* f = fopen(path.c_str(), "r");
    if (f == nullptr) return 0.0f;
    float best = 0.0f;
    if (fscanf(f, "%f", &best) != 1) best = 0.0f;
    fclose(f);
    return best;
}

void saveBestScore(float best) {
    char* base = SDL_GetPrefPath("dimon", "CarGame");
    if (base == nullptr) return;
    const std::string path = std::string(base) + "best.txt";
    SDL_free(base);
    FILE* f = fopen(path.c_str(), "w");
    if (f == nullptr) return;
    fprintf(f, "%.0f", best);
    fclose(f);
}

}  // namespace

int main(int argc, char* argv[]) {
    (void)argc;
    (void)argv;

    if (SDL_Init(SDL_INIT_VIDEO) != 0) {
        return 1;
    }
    srand(static_cast<unsigned>(SDL_GetTicks()));

    SDL_Window* window = SDL_CreateWindow(
        "CarGame", SDL_WINDOWPOS_CENTERED, SDL_WINDOWPOS_CENTERED, kLogicalW, kLogicalH,
        SDL_WINDOW_SHOWN | SDL_WINDOW_RESIZABLE | SDL_WINDOW_FULLSCREEN_DESKTOP);
    if (window == nullptr) {
        SDL_Quit();
        return 1;
    }

    SDL_Renderer* renderer =
        SDL_CreateRenderer(window, -1, SDL_RENDERER_ACCELERATED | SDL_RENDERER_PRESENTVSYNC);
    if (renderer == nullptr) {
        renderer = SDL_CreateRenderer(window, -1, 0);
    }
    if (renderer == nullptr) {
        SDL_DestroyWindow(window);
        SDL_Quit();
        return 1;
    }
    SDL_RenderSetLogicalSize(renderer, kLogicalW, kLogicalH);

    float playerX = static_cast<float>(laneCenterX(1));
    float targetX = playerX;
    float roadSpeed = kBaseSpeed;
    float scroll = 0.0f;
    float distance = 0.0f;
    float spawnTimer = 0.0f;
    float crashCooldown = 0.0f;
    float best = loadBestScore();
    bool crashed = false;
    Uint32 lastTicks = SDL_GetTicks();
    std::vector<EnemyCar> enemies;

    bool running = true;
    while (running) {
        const Uint32 now = SDL_GetTicks();
        float dt = static_cast<float>(now - lastTicks) / 1000.0f;
        lastTicks = now;
        if (dt > 0.1f) dt = 0.1f;

        SDL_Event event;
        while (SDL_PollEvent(&event)) {
            switch (event.type) {
                case SDL_QUIT:
                    running = false;
                    break;
                case SDL_FINGERDOWN: {
                    if (crashed && crashCooldown <= 0.0f) {
                        crashed = false;
                        distance = 0.0f;
                        roadSpeed = kBaseSpeed;
                        spawnTimer = 0.0f;
                        enemies.clear();
                        playerX = static_cast<float>(laneCenterX(kLaneCount / 2));
                        targetX = playerX;
                        break;
                    }
                    const float tx = event.tfinger.x * static_cast<float>(kLogicalW);
                    targetX = tx;
                    break;
                }
                case SDL_FINGERMOTION: {
                    const float tx = event.tfinger.x * static_cast<float>(kLogicalW);
                    targetX = tx;
                    break;
                }
                case SDL_MOUSEBUTTONDOWN:
                case SDL_MOUSEMOTION: {
                    if (event.button.which >= 0) {
                        float scaleW = 1.0f;
                        float scaleH = 1.0f;
                        SDL_RenderGetScale(renderer, &scaleW, &scaleH);
                        if (scaleW > 0.0f) {
                            targetX = static_cast<float>(event.button.x) / scaleW;
                        }
                    }
                    break;
                }
                case SDL_KEYDOWN:
                    if (event.key.keysym.sym == SDLK_LEFT) targetX -= 90.0f;
                    if (event.key.keysym.sym == SDLK_RIGHT) targetX += 90.0f;
                    break;
                default:
                    break;
            }
        }

        if (crashCooldown > 0.0f) crashCooldown -= dt;

        if (!crashed) {
            roadSpeed = kBaseSpeed + distance / 900.0f;
            if (roadSpeed > kMaxSpeed) roadSpeed = kMaxSpeed;
            distance += roadSpeed * dt;
            scroll += roadSpeed * dt;
            if (scroll > 80.0f) scroll -= 80.0f;

            const float maxX = static_cast<float>(kRoadX + kRoadW - kCarW / 2 - 6);
            const float minX = static_cast<float>(kRoadX + kCarW / 2 + 6);
            if (targetX < minX) targetX = minX;
            if (targetX > maxX) targetX = maxX;
            playerX += (targetX - playerX) * (9.0f * dt);
            if (playerX < minX) playerX = minX;
            if (playerX > maxX) playerX = maxX;

            spawnTimer -= dt;
            const float interval = 340.0f / roadSpeed + 0.35f;
            if (spawnTimer <= 0.0f) {
                spawnTimer = interval;
                const int lane = rand() % kLaneCount;
                bool blocked = false;
                for (const EnemyCar& e : enemies) {
                    if (e.lane == lane && e.y < 180.0f) blocked = true;
                }
                if (!blocked) {
                    EnemyCar car;
                    car.lane = lane;
                    car.x = static_cast<float>(laneCenterX(lane));
                    car.y = -static_cast<float>(kCarH);
                    enemies.push_back(car);
                }
            }

            const float enemySpeed = roadSpeed * 0.42f;
            for (EnemyCar& e : enemies) {
                e.y += (roadSpeed - enemySpeed) * dt;
            }
            enemies.erase(
                std::remove_if(enemies.begin(), enemies.end(),
                               [](const EnemyCar& e) {
                                   return e.y > kLogicalH + static_cast<float>(kCarH);
                               }),
                enemies.end());

            for (const EnemyCar& e : enemies) {
                if (intersects(playerX, kPlayerY, e.x, e.y, 22.0f)) {
                    crashed = true;
                    crashCooldown = 0.6f;
                    if (distance > best) {
                        best = distance;
                        saveBestScore(best);
                    }
                    break;
                }
            }
        } else if (crashCooldown <= 0.0f && !enemies.empty()) {
            enemies.clear();
            targetX = playerX;
        }

        SDL_SetRenderDrawColor(renderer, kPalette.grass.r, kPalette.grass.g, kPalette.grass.b,
                               kPalette.grass.a);
        SDL_RenderClear(renderer);

        SDL_SetRenderDrawColor(renderer, kPalette.asphalt.r, kPalette.asphalt.g,
                               kPalette.asphalt.b, kPalette.asphalt.a);
        SDL_Rect road{kRoadX, 0, kRoadW, kLogicalH};
        SDL_RenderFillRect(renderer, &road);

        SDL_SetRenderDrawColor(renderer, kPalette.edge.r, kPalette.edge.g, kPalette.edge.b,
                               kPalette.edge.a);
        SDL_Rect leftEdge{kRoadX + 4, 0, 6, kLogicalH};
        SDL_Rect rightEdge{kRoadX + kRoadW - 10, 0, 6, kLogicalH};
        SDL_RenderFillRect(renderer, &leftEdge);
        SDL_RenderFillRect(renderer, &rightEdge);

        SDL_SetRenderDrawColor(renderer, kPalette.dash.r, kPalette.dash.g, kPalette.dash.b,
                               kPalette.dash.a);
        for (int lane = 1; lane < kLaneCount; ++lane) {
            const int x = kRoadX + lane * kLaneW - 3;
            for (float yy = -80.0f + scroll; yy < kLogicalH; yy += 160.0f) {
                SDL_Rect dash{x, static_cast<int>(yy), 6, 70};
                SDL_RenderFillRect(renderer, &dash);
            }
        }

        for (const EnemyCar& e : enemies) {
            drawCar(renderer, e.x, e.y, kPalette.enemyBody, kPalette.enemyRoof);
        }
        drawCar(renderer, playerX, kPlayerY, kPalette.playerBody, kPalette.playerRoof);

        const int meters = static_cast<int>(distance / 10.0f);
        const std::string scoreText = std::to_string(meters) + " M";
        drawText(renderer, scoreText, kLogicalW / 2, 24, 6, kPalette.white);
        const int bestMeters = static_cast<int>(best / 10.0f);
        drawText(renderer, "BEST " + std::to_string(bestMeters) + " M", kLogicalW / 2,
                 24 + 5 * 6 + 18, 3, kPalette.dim);

        if (crashed) {
            SDL_SetRenderDrawColor(renderer, 0, 0, 0, 150);
            SDL_Rect overlay{0, 0, kLogicalW, kLogicalH};
            SDL_RenderFillRect(renderer, &overlay);
            drawText(renderer, "GAME OVER", kLogicalW / 2, 250, 10, kPalette.white);
            drawText(renderer, scoreText, kLogicalW / 2, 360, 6, kPalette.white);
            drawText(renderer, "BEST " + std::to_string(bestMeters) + " M", kLogicalW / 2, 430, 4,
                     kPalette.dim);
            if (crashCooldown <= 0.0f) {
                drawText(renderer, "TAP TO RESTART", kLogicalW / 2, 540, 4, kPalette.white);
            }
        }

        SDL_RenderPresent(renderer);
    }

    SDL_DestroyRenderer(renderer);
    SDL_DestroyWindow(window);
    SDL_Quit();
    return 0;
}
