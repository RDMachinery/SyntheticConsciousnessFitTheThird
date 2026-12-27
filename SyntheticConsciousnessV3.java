import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

/**
 * Synthetic Consciousness V3 - Igor Aleksander's five axioms in a two-dimensional world.
 *
 *   java SyntheticConsciousnessV3.java                open the window
 *   java SyntheticConsciousnessV3.java test           one pass/fail test per axiom, axiom on and off
 *   java SyntheticConsciousnessV3.java experiment     lifetimes in random worlds, each part switched off
 *
 * Two rules govern the design.
 *
 *   1. THE MIND IS SEALED. The Mind class never touches the World class. All it receives is a
 *      Percept: what the eye and skin report, relative to the body, plus hunger, pain and taste.
 *      It is never told its x,y position. It has to work that out, and it can be wrong.
 *
 *   2. THE BODY ACTS ONLY THROUGH THE MIND. There is no second controller. Every number shown
 *      in the window is the number the decision was made with.
 *
 * Aleksander's numbering is kept: 1 Presence, 2 Imagination, 3 Attention, 4 Planning, 5 Emotion.
 */
public class SyntheticConsciousnessV3 {

    // Directions: 0 stay, 1 north, 2 east, 3 south, 4 west
    static final int[] DX = {0, 0, 1, 0, -1}, DY = {0, -1, 0, 1, 0};
    // The eye is narrow: a 3x3 patch in any of 24 positions around the body, nearest ring first.
    static final int[][] LOOK = {{0, -3}, {3, -3}, {3, 0}, {3, 3}, {0, 3}, {-3, 3}, {-3, 0}, {-3, -3},
            {0, -6}, {3, -6}, {6, -6}, {6, -3}, {6, 0}, {6, 3}, {6, 6}, {3, 6},
            {0, 6}, {-3, 6}, {-6, 6}, {-6, 3}, {-6, 0}, {-6, -3}, {-6, -6}, {-3, -6}};
    static final int GAZES = LOOK.length;
    static final int NONE = 0, BERRY = 1, MELON = 2;
    static final double MAX_ENERGY = 100;

    // ==================================================================
    //  THE SWITCHES
    // ==================================================================
    static final class Config {
        boolean presence = true, imagination = true, attention = true, planning = true, emotion = true;
        // finer switches, used by the experiment to check that no part is along for the ride
        boolean hunger = true, fear = true, curiosity = true, selfCorrection = true, threatForecast = true;

        static Config without(String part) {
            Config c = new Config();
            c.set(part, false);
            return c;
        }
        void set(String part, boolean on) {
            switch (part) {
                case "none" -> { }
                case "presence" -> presence = on;
                case "imagination" -> imagination = on;
                case "attention" -> attention = on;
                case "planning" -> planning = on;
                case "emotion" -> emotion = on;
                case "hunger" -> hunger = on;
                case "fear" -> fear = on;
                case "curiosity" -> curiosity = on;
                case "self-correction" -> selfCorrection = on;
                case "threat forecast" -> threatForecast = on;
                default -> throw new IllegalArgumentException(part);
            }
        }
    }

    // ==================================================================
    //  THE ONLY TRAFFIC BETWEEN WORLD AND MIND
    // ==================================================================

    /** One seen or touched cell, given relative to the body, never in world coordinates. */
    record Seen(int dx, int dy, boolean wall, int floor, int bush, boolean ripe, boolean threat) { }

    /** Everything the agent is told on one step. */
    static final class Percept {
        final List<Seen> cells = new ArrayList<>();
        boolean bumped;          // walked into a wall
        double energy;           // felt from inside
        boolean pain;            // the threat struck
        int tasted = NONE;       // what was just eaten ...
        double nourishment;      // ... and how filling it was
    }

    /** Everything the agent can do: step, eat, and point its eye. */
    record Act(int move, boolean eat, int gaze) { }

    /** Straight line between two cells, used by the real eye and by the mind's idea of its eye. */
    interface Opaque { boolean at(int x, int y); }
    static boolean clearLine(int x0, int y0, int x1, int y1, Opaque wall) {
        int dx = Math.abs(x1 - x0), dy = Math.abs(y1 - y0), n = Math.max(dx, dy);
        for (int i = 1; i < n; i++) {
            int x = x0 + (int) Math.round((x1 - x0) * (double) i / n);
            int y = y0 + (int) Math.round((y1 - y0) * (double) i / n);
            if (wall.at(x, y)) return false;
        }
        return true;
    }

    // ==================================================================
    //  THE WORLD
    // ==================================================================
    static final class World {
        static final double SLIP = 0.05;             // legs sometimes slip and nobody tells the mind
        static final double STRIKE = 45;
        static final double[] FOOD = {0, 15, 45};    // energy in nothing, a berry, a melon

        final int w, h;
        final boolean[][] wall;
        final int[][] floor, bush, regrow, crops;    // regrow: 0 = ripe, else steps to wait; crops left before it withers
        final Random rng;
        int ax, ay;                                  // the agent's true position (never leaves this class)
        double energy = 80;
        boolean threatPresent, threatFrozen, seasons;
        boolean hunting = true;                      // the threat's own mood: hunting, or drowsy and harmless
        private int moodLeft = Integer.MAX_VALUE;
        int tx, ty, rest = 0, chase = 0;
        private int wx, wy;
        int time = 0, meals = 0, strikes = 0;
        int lastGaze = 0;
        private boolean bumped, pain;
        private int tasted;
        private double nourishment;

        World(int w, int h, Random rng) {
            this.w = w; this.h = h; this.rng = rng;
            wall = new boolean[w][h]; floor = new int[w][h]; bush = new int[w][h]; regrow = new int[w][h]; crops = new int[w][h];
            for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) floor[x][y] = rng.nextInt(5);
        }

        /** A random house of rooms and doorways with bushes and one prowling threat. */
        static World random(long seed) {
            Random r = new Random(seed);
            World o = new World(25, 17, r);
            int[] vx = {0, 8, 16, 24}, hy = {0, 8, 16};
            for (int x = 0; x < o.w; x++) for (int y = 0; y < o.h; y++)
                for (int i = 0; i < 4; i++) if (x == vx[i] || (i < 3 && y == hy[i])) o.wall[x][y] = true;
            for (int cy = 0; cy < 2; cy++) for (int i = 1; i <= 2; i++)          // doors east-west
                door(o, vx[i], hy[cy] + 2 + r.nextInt(5), true);
            int skip = r.nextInt(6);                                            // one north-south door may be missing
            for (int cx = 0; cx < 3; cx++) if (cx != skip) door(o, vx[cx] + 2 + r.nextInt(5), 8, false);
            for (int i = 0; i < 22; i++) {                                      // loose pillars
                int x = 1 + r.nextInt(o.w - 2), y = 1 + r.nextInt(o.h - 2);
                if (o.wall[x][y]) continue;
                int near = 0;
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) if (o.wall[x + dx][y + dy]) near++;
                if (near == 0) o.wall[x][y] = true;
            }
            for (int i = 0; i < 12; i++) o.sprout(i < 4 ? MELON : BERRY);
            o.seasons = true;
            o.moodLeft = 100 + r.nextInt(200);
            int[] a = o.openCell(); o.ax = a[0]; o.ay = a[1];
            o.threatPresent = true;
            int[] t; do { t = o.openCell(); } while (Math.abs(t[0] - a[0]) + Math.abs(t[1] - a[1]) < 10);
            o.tx = t[0]; o.ty = t[1]; o.newWaypoint();
            return o;
        }
        private static void door(World o, int x, int y, boolean vertical) {
            o.wall[x][y] = false;
            if (vertical) o.wall[x][y + 1 < o.h - 1 && y % 8 != 7 ? y + 1 : y - 1] = false;
            else o.wall[x + 1 < o.w - 1 && x % 8 != 7 ? x + 1 : x - 1][y] = false;
        }
        /** A new bush comes up somewhere at random. */
        private void sprout(int kind) {
            int[] c; do { c = openCell(); } while (bush[c[0]][c[1]] != NONE || (c[0] == ax && c[1] == ay));
            bush[c[0]][c[1]] = kind; regrow[c[0]][c[1]] = 0; crops[c[0]][c[1]] = 1 + rng.nextInt(3);
        }
        int[] openCell() {
            while (true) {
                int x = rng.nextInt(w), y = rng.nextInt(h);
                if (!wall[x][y]) return new int[]{x, y};
            }
        }
        private void newWaypoint() { int[] c = openCell(); wx = c[0]; wy = c[1]; }

        boolean solid(int x, int y) { return x < 0 || y < 0 || x >= w || y >= h || wall[x][y]; }
        boolean canSee(int x0, int y0, int x1, int y1) { return clearLine(x0, y0, x1, y1, this::solid); }

        /** Steps to a target around walls; returns the first direction to take (0 if there or unreachable). */
        int towards(int x, int y, int gx, int gy) {
            int[][] d = distances(gx, gy);
            int best = 0;
            for (int m = 1; m < 5; m++)
                if (!solid(x + DX[m], y + DY[m]) && d[x + DX[m]][y + DY[m]] < d[x + DX[best]][y + DY[best]]) best = m;
            return best;
        }
        int[][] distances(int gx, int gy) {
            int[][] d = new int[w][h];
            for (int[] r : d) Arrays.fill(r, 9999);
            ArrayDeque<int[]> q = new ArrayDeque<>();
            d[gx][gy] = 0; q.add(new int[]{gx, gy});
            while (!q.isEmpty()) {
                int[] c = q.poll();
                for (int m = 1; m < 5; m++) {
                    int nx = c[0] + DX[m], ny = c[1] + DY[m];
                    if (!solid(nx, ny) && d[nx][ny] == 9999) { d[nx][ny] = d[c[0]][c[1]] + 1; q.add(new int[]{nx, ny}); }
                }
            }
            return d;
        }

        boolean alive() { return energy > 0; }

        /** Carry out one act, then let the rest of the world move. */
        void step(Act a) {
            time++;
            bumped = false; pain = false; tasted = NONE; nourishment = 0;
            lastGaze = a.gaze();
            energy -= a.move() == 0 ? 0.3 : 0.5;
            if (a.eat() && bush[ax][ay] != NONE && regrow[ax][ay] == 0) {
                tasted = bush[ax][ay]; nourishment = FOOD[tasted];
                energy = Math.min(MAX_ENERGY, energy + nourishment);
                regrow[ax][ay] = 150 + rng.nextInt(150);
                if (seasons && --crops[ax][ay] <= 0) { int k = bush[ax][ay]; bush[ax][ay] = NONE; sprout(k); }
                meals++;
            } else if (a.move() != 0) {
                int nx = ax + DX[a.move()], ny = ay + DY[a.move()];
                if (solid(nx, ny)) bumped = true;
                else if (rng.nextDouble() >= SLIP) { ax = nx; ay = ny; }        // a slip gives no signal at all
            }
            for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) if (regrow[x][y] > 0) regrow[x][y]--;
            if (threatPresent && !threatFrozen) moveThreat();
        }

        private void moveThreat() {
            if (rest > 0) rest--;
            if (--moodLeft <= 0) { hunting = !hunting; moodLeft = 150 + rng.nextInt(250); }
            int dist = Math.abs(tx - ax) + Math.abs(ty - ay);
            if (hunting && rest == 0 && dist <= 7 && canSee(tx, ty, ax, ay)) chase = 5; else if (chase > 0) chase--;
            if (hunting ? time % 4 != 0 : time % 3 == 0) {                    // drowsy threats amble
                int m;
                if (rest == 0 && chase > 0) m = towards(tx, ty, ax, ay);
                else {
                    if ((tx == wx && ty == wy) || rng.nextInt(60) == 0) newWaypoint();
                    m = towards(tx, ty, wx, wy);
                }
                tx += DX[m]; ty += DY[m];
            }
            if (hunting && rest == 0 && Math.abs(tx - ax) + Math.abs(ty - ay) <= 1) {
                pain = true; strikes++; energy -= STRIKE; rest = 30; chase = 0; newWaypoint();
            }
        }

        /** The senses: touch covers the 3x3 around the body, the eye one 3x3 patch, blocked by walls. */
        Percept sense(int gaze) {
            Percept p = new Percept();
            boolean[][] done = new boolean[15][15];
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) add(p, done, dx, dy);
            for (int[] c : patch(gaze)) if (canSee(ax, ay, ax + c[0], ay + c[1])) add(p, done, c[0], c[1]);
            p.bumped = bumped; p.energy = energy; p.pain = pain; p.tasted = tasted; p.nourishment = nourishment;
            return p;
        }
        private void add(Percept p, boolean[][] done, int dx, int dy) {
            int x = ax + dx, y = ay + dy;
            if (x < 0 || y < 0 || x >= w || y >= h || done[dx + 7][dy + 7]) return;
            done[dx + 7][dy + 7] = true;
            p.cells.add(new Seen(dx, dy, wall[x][y], floor[x][y], bush[x][y],
                    bush[x][y] != NONE && regrow[x][y] == 0, threatPresent && tx == x && ty == y));
        }
    }

    /** The cells, relative to the body, covered by the eye in one of its positions. */
    static int[][] patch(int gaze) { return PATCHES[gaze]; }
    private static final int[][][] PATCHES = new int[GAZES][9][];
    static {
        for (int g = 0; g < GAZES; g++) for (int i = 0; i < 9; i++)
            PATCHES[g][i] = new int[]{LOOK[g][0] + i % 3 - 1, LOOK[g][1] + i / 3 - 1};
    }

    // ==================================================================
    //  THE MIND
    //  Nothing below this line, down to the end of the class, refers to World.
    // ==================================================================
    static final class Mind {
        static final int N = 81, MID = N / 2;                 // private map; it starts at its own centre
        static final int UNKNOWN = 0, OPEN = 1, WALL = 2;
        // With emotion switched off, feelings are frozen at the best constants found by a search:
        // the strongest opponent available, so that live feelings have to earn their place.
        static final double FLAT_HUNGER = 0.7, FLAT_FEAR = 0.1, FLAT_CURIOSITY = 0.6;
        static final double REGROWTH_GUESS = 200;             // innate: how long bare bushes tend to stay bare

        enum Kind { EAT, EXPLORE, REFUGE, REST, WANDER }

        /** One imagined future: go there, for this, at this cost. */
        static final class Option {
            final Kind kind; final int x, y, steps; final double benefit, cost; double score, risk;
            List<int[]> path; boolean detour;
            Option(Kind k, int x, int y, int steps, double benefit, double cost) {
                kind = k; this.x = x; this.y = y; this.steps = steps; this.benefit = benefit; this.cost = cost;
                score = benefit - cost;
            }
        }

        final Config cfg;
        private final Random rng;
        int now = 0;

        // --- Presence: the inner world and the self placed in it ---
        int[][] type, floor, bush, lastSeen;
        boolean[][] ripe;
        boolean[][][] walked;                                 // moves actually made, by cell and direction
        int px = MID, py = MID;                               // where I believe I am
        int minX = MID, maxX = MID, minY = MID, maxY = MID, known = 0;
        int corrections = 0;
        private int lastMove = 0;
        // --- Imagination: where the threat may be by now, and where moves would lead ---
        double[][] threat = new double[N][N];
        private double[][] spare = new double[N][N];
        boolean threatInView;
        private double[][] routeCost = new double[N][N];
        private int[][] routeSteps = new int[N][N], cameBy = new int[N][N];
        // --- Attention ---
        int gaze = 0;
        double[] gazeScore = new double[GAZES];
        private final int[] lookedAt = new int[GAZES];
        { Arrays.fill(lookedAt, -99); }
        // --- Emotion ---
        double hunger = 0.3, fear = 0, curiosity = 0.7;
        final double[] taste = {0, 30, 30};                   // expected nourishment, learned by eating
        private final int[] tastings = new int[3];
        private int novelty, threatX, threatY, threatSeen = -99;
        // --- Planning ---
        List<Option> options = new ArrayList<>();
        Option chosen;
        List<int[]> route = new ArrayList<>();

        Mind(Config cfg, long seed) { this.cfg = cfg; rng = new Random(seed); blankMap(); }

        private void blankMap() {
            type = new int[N][N]; floor = new int[N][N]; bush = new int[N][N]; lastSeen = new int[N][N];
            ripe = new boolean[N][N]; walked = new boolean[N][N][5];
            for (double[] r : threat) Arrays.fill(r, 0);
            px = py = minX = maxX = minY = maxY = MID; known = 0; chosen = null;
        }

        /** One moment of mind: percept in, act out. */
        Act think(Percept p) {
            now++;
            presence(p);
            emotion(p);
            forecastThreat(p);
            imagine();
            plan();
            attend();
            boolean eat = chosen.kind == Kind.EAT && chosen.x == px && chosen.y == py;
            lastMove = eat ? 0 : route.isEmpty() ? 0 : route.get(0)[2];
            return new Act(lastMove, eat, gaze);
        }

        /** Used only by the tests: the experimenter leads the body, and the mind feels its legs move. */
        Act thinkWhileLed(Percept p, int move) {
            led = move;
            Act a = think(p);
            led = -1; lastMove = move;
            return a;
        }
        private int led = -1;

        // ---- AXIOM 1: PRESENCE ----------------------------------------
        // Keep a map built from the senses, and a belief about where in it I am.
        private void presence(Percept p) {
            if (!cfg.presence) blankMap();                    // no inner world: only this instant exists
            else {
                int ox = px, oy = py;
                int ex = clamp(px + (p.bumped ? 0 : DX[lastMove])), ey = clamp(py + (p.bumped ? 0 : DY[lastMove]));
                int bx = ex, by = ey;
                if (cfg.selfCorrection) {
                    // Which position makes what I see agree best with what I remember?
                    double best = agreement(p, ex, ey) + 0.5;
                    double stayed = agreement(p, ox, oy);
                    if (stayed > best) { best = stayed; bx = ox; by = oy; }
                    for (int m = 1; m < 5; m++) {
                        int cx = clamp(ex + DX[m]), cy = clamp(ey + DY[m]);
                        double s = agreement(p, cx, cy) - 6;
                        if (s > best) { best = s; bx = cx; by = cy; }
                    }
                    if (bx != ex || by != ey) corrections++;
                }
                px = bx; py = by;
                if (lastMove != 0 && px == ox + DX[lastMove] && py == oy + DY[lastMove]) {
                    walked[ox][oy][lastMove] = true;
                    walked[px][py][lastMove <= 2 ? lastMove + 2 : lastMove - 2] = true;
                }
            }
            novelty = 0;
            for (Seen s : p.cells) {
                int x = px + s.dx(), y = py + s.dy();
                if (x < 1 || y < 1 || x >= N - 1 || y >= N - 1) continue;
                if (type[x][y] == UNKNOWN) { novelty++; known++; }
                type[x][y] = s.wall() ? WALL : OPEN;
                floor[x][y] = s.floor(); bush[x][y] = s.bush(); ripe[x][y] = s.ripe(); lastSeen[x][y] = now;
                minX = Math.min(minX, x); maxX = Math.max(maxX, x); minY = Math.min(minY, y); maxY = Math.max(maxY, y);
            }
        }
        private double agreement(Percept p, int cx, int cy) {
            double s = 0;
            for (Seen c : p.cells) {
                int x = cx + c.dx(), y = cy + c.dy();
                if (x < 0 || y < 0 || x >= N || y >= N || type[x][y] == UNKNOWN) continue;
                boolean same = (type[x][y] == WALL) == c.wall() && (c.wall() || floor[x][y] == c.floor());
                s += same ? 1 : -2;
            }
            return s;
        }
        private static int clamp(int v) { return Math.max(1, Math.min(N - 2, v)); }

        // ---- AXIOM 5: EMOTION -----------------------------------------
        // Three feelings, each with its own cause and its own effect on what is wanted.
        private void emotion(Percept p) {
            if (p.tasted != NONE) {
                int k = p.tasted; tastings[k]++;
                taste[k] += (p.nourishment - taste[k]) / Math.min(5, tastings[k]);
            }
            double lack = 1 - p.energy / MAX_ENERGY;
            hunger = Math.max(0, Math.min(1, lack));
            curiosity = Math.max(0.1, Math.min(1, curiosity + 0.01 - 0.004 * novelty));
            // Fear is a judgement of intent: a threat that closes in is frightening, one that ambles about is not.
            for (Seen s : p.cells) if (s.threat()) {
                int x = px + s.dx(), y = py + s.dy();
                int gap = now - threatSeen;
                if (gap <= 4) {
                    int was = Math.abs(threatX - px) + Math.abs(threatY - py), is = Math.abs(x - px) + Math.abs(y - py);
                    int closed = Math.max(0, Math.min(gap, was - is));
                    fear += UP * closed - DOWN * (gap - closed);
                } else fear = Math.max(fear, MEET);            // just met: wary until its intentions are clear
                threatX = x; threatY = y; threatSeen = now;
            }
            fear = Math.max(0.05, Math.min(1, CALM + (fear - CALM) * EASE));
            if (p.pain) fear = RELIEF;                        // innate: once it has struck, it backs off for a while
            if (!cfg.emotion || !cfg.hunger) hunger = FLAT_HUNGER;
            if (!cfg.emotion || !cfg.fear) fear = FLAT_FEAR;
            if (!cfg.emotion || !cfg.curiosity) curiosity = FLAT_CURIOSITY;
        }

        // ---- AXIOM 2: IMAGINATION (the threat) ------------------------
        // Spread the threat's possible whereabouts through the map while it is out of sight.
        private void forecastThreat(Percept p) {
            threatInView = false;
            int sx = 0, sy = 0;
            for (Seen s : p.cells) if (s.threat()) { threatInView = true; sx = px + s.dx(); sy = py + s.dy(); }
            if (threatInView) {
                for (double[] r : threat) Arrays.fill(r, 0);
                if (sx >= 0 && sy >= 0 && sx < N && sy < N) threat[sx][sy] = 1;
                return;
            }
            if (cfg.imagination && cfg.threatForecast) {
                double[][] t = spare;
                for (double[] r : t) Arrays.fill(r, 0);
                for (int x = minX; x <= maxX; x++) for (int y = minY; y <= maxY; y++) {
                    if (threat[x][y] < 1e-6) continue;
                    double share = threat[x][y] * 0.2;        // it might step any way there is room
                    t[x][y] += threat[x][y];
                    for (int m = 1; m < 5; m++)
                        if (type[x + DX[m]][y + DY[m]] == OPEN) { t[x + DX[m]][y + DY[m]] += share; t[x][y] -= share; }
                }
                spare = threat; threat = t;
            }
            double sum = 0, before = 0;
            for (double[] r : threat) for (double v : r) before += v;
            for (Seen s : p.cells) {                          // it is certainly not where I can see it isn't
                int x = px + s.dx(), y = py + s.dy();
                if (x >= 0 && y >= 0 && x < N && y < N) threat[x][y] = 0;
            }
            for (double[] r : threat) for (double v : r) sum += v;
            if (cfg.imagination && cfg.threatForecast && before > 0.05 && sum < 0.05 * before) {
                // It is not where I pictured it, but it has not vanished: it must be near there, out of my sight.
                int reach = 2 + (now - threatSeen);
                for (int x = Math.max(minX, threatX - reach); x <= Math.min(maxX, threatX + reach); x++)
                    for (int y = Math.max(minY, threatY - reach); y <= Math.min(maxY, threatY + reach); y++)
                        if (type[x][y] == OPEN && lastSeen[x][y] != now && Math.abs(x - threatX) + Math.abs(y - threatY) <= reach) { threat[x][y] += 1; sum += 1; }
            }
            double k = sum > 1e-9 && (cfg.imagination && cfg.threatForecast || sum > 0.02) ? Math.min(before, 1) * FORGET / sum : 0;
            for (double[] r : threat) for (int i = 0; i < N; i++) r[i] *= k;
        }

        private final int[][] dangerAt = new int[N][N];
        private final double[][] dangerOf = new double[N][N];
        /** How dangerous a cell feels: threat belief on it and close around it. */
        double danger(int x, int y) {
            if (dangerAt[x][y] == now) return dangerOf[x][y];      // worked out already this moment
            double d = 0;
            for (int i = -3; i <= 3; i++) for (int j = -3 + Math.abs(i); j <= 3 - Math.abs(i); j++) {
                int a = x + i, b = y + j;
                if (a < 0 || b < 0 || a >= N || b >= N || threat[a][b] == 0) continue;
                int r = Math.abs(i) + Math.abs(j);
                d += threat[a][b] * (r <= 1 ? 1 : r == 2 ? 0.6 : 0.3);
            }
            dangerAt[x][y] = now; dangerOf[x][y] = d * d;
            return d * d;                                     // a faint possibility is far less than half a certainty
        }

        // ---- AXIOM 2: IMAGINATION (rehearsal) -------------------------
        // Before moving, act a plan out in the head: here is my route, here is where the threat may be,
        // now let both run. Fear decides how many of the imagined threats mean harm.
        static final int REHEARSALS = 12, HORIZON = 16;
        private final int[] ghostX = new int[REHEARSALS], ghostY = new int[REHEARSALS];
        double threatNear;                                    // belief that the threat is close enough to matter
        private void summonGhosts() {
            threatNear = 0;
            if (!cfg.imagination || !cfg.threatForecast) return;
            double sum = 0;
            for (int x = minX; x <= maxX; x++) for (int y = minY; y <= maxY; y++)
                if (threat[x][y] > 0 && Math.abs(x - px) + Math.abs(y - py) <= 18) sum += threat[x][y];
            if (sum < 0.05) return;
            threatNear = sum;
            int k = 0; double run = 0;                        // places drawn evenly through the belief
            for (int x = minX; x <= maxX; x++) for (int y = minY; y <= maxY; y++) {
                if (threat[x][y] <= 0 || Math.abs(x - px) + Math.abs(y - py) > 18) continue;
                run += threat[x][y];
                while (k < REHEARSALS && (k + 0.5) / REHEARSALS * sum <= run + 1e-12) { ghostX[k] = x; ghostY[k] = y; k++; }
            }
        }
        /** Chance of being caught if I follow this route and then wait there. */
        double rehearse(List<int[]> path) {
            if (threatNear == 0) return 0;
            double caught = 0;
            for (int k = 0; k < REHEARSALS; k++) {
                boolean hostile = ((k * 5) % REHEARSALS + 0.5) / REHEARSALS < fear;
                if (!hostile) continue;
                int gx = ghostX[k], gy = ghostY[k], x = px, y = py, chase = 0, drift = 1 + k % 4;
                boolean hit = false;
                for (int t = 0; t < HORIZON && !hit; t++) {
                    if (t < path.size()) { x = path.get(t)[0]; y = path.get(t)[1]; }
                    int d = Math.abs(gx - x) + Math.abs(gy - y);
                    if (d <= 7 && clearLine(gx, gy, x, y, this::blocked)) chase = 5; else if (chase > 0) chase--;
                    if ((t + k) % 4 != 0) {
                        int m = drift;
                        if (chase > 0) {
                            int ex = x - gx, ey = y - gy, h = ex > 0 ? 2 : 4, v = ey > 0 ? 3 : 1;
                            m = Math.abs(ex) >= Math.abs(ey) ? h : v;
                            if (blocked(gx + DX[m], gy + DY[m])) m = m == h ? (ey == 0 ? drift : v) : (ex == 0 ? drift : h);
                        }
                        if (blocked(gx + DX[m], gy + DY[m])) drift = 1 + (drift + k) % 4;
                        else { gx += DX[m]; gy += DY[m]; }
                    }
                    if (Math.abs(gx - x) + Math.abs(gy - y) <= 1) hit = true;
                }
                if (hit) caught += 1;
                else if (chase > 0) caught += 0.3 * Math.max(0, 1 - (Math.abs(gx - x) + Math.abs(gy - y)) / 8.0);   // not caught yet, but not clear of it
            }
            return threatNear * caught / REHEARSALS;
        }
        private boolean blocked(int x, int y) { return x < 0 || y < 0 || x >= N || y >= N || type[x][y] != OPEN; }

        // ---- AXIOM 2: IMAGINATION (the self) --------------------------
        // "If I were there and stepped that way, where would I be?" Without imagination the only
        // answers are moves already made in the past, and what is in plain view this instant.
        private boolean wouldWork(int x, int y, int m) {
            int nx = x + DX[m], ny = y + DY[m];
            if (nx < 1 || ny < 1 || nx >= N - 1 || ny >= N - 1 || type[nx][ny] != OPEN) return false;
            if (cfg.imagination) return true;
            boolean inView = lastSeen[x][y] == now && lastSeen[nx][ny] == now;
            return inView || walked[x][y][m];
        }
        /** Walk the inner map in the mind, outward from here, without moving the body. */
        private void imagine() {
            summonGhosts();
            walkMap(cfg.planning ? DREAD * fear : 0);          // weighing risk against distance is the planner's job
        }
        private void walkMap(double dread) {
            for (int x = minX; x <= maxX; x++) for (int y = minY; y <= maxY; y++) { routeCost[x][y] = 1e9; routeSteps[x][y] = 9999; cameBy[x][y] = 0; }
            PriorityQueue<double[]> q = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
            routeCost[px][py] = 0; routeSteps[px][py] = 0;
            q.add(new double[]{0, px, py});
            while (!q.isEmpty()) {
                double[] c = q.poll();
                int x = (int) c[1], y = (int) c[2];
                if (c[0] > routeCost[x][y]) continue;
                for (int m = 1; m < 5; m++) {
                    if (!wouldWork(x, y, m)) continue;
                    int nx = x + DX[m], ny = y + DY[m];
                    double k = c[0] + STEP_COST + (dread > 0 ? dread * danger(nx, ny) : 0);
                    if (k < routeCost[nx][ny] - 1e-9) {
                        routeCost[nx][ny] = k; routeSteps[nx][ny] = routeSteps[x][y] + 1; cameBy[nx][ny] = m;
                        q.add(new double[]{k, nx, ny});
                    }
                }
            }
        }
        static final double STEP_COST = 0.06;
        static final double APPETITE = 10, DREAD = 1, REFUGE = 4, FORGET = 0.99;

        /** How likely it is that a bush has food on it now. */
        double expectRipe(int x, int y) {
            return ripe[x][y] ? 1 : 1 - Math.exp(-Math.pow((now - lastSeen[x][y]) / REGROWTH_GUESS, 2));
        }

        // ---- AXIOM 4: PLANNING ----------------------------------------
        // Weigh the imagined futures against each other and commit to one.
        private void plan() {
            Option before = chosen;
            options = new ArrayList<>();
            for (int x = minX; x <= maxX; x++) for (int y = minY; y <= maxY; y++) {
                int n = routeSteps[x][y];
                if (n == 9999) continue;
                double fade = Math.pow(FADE, n);
                if (bush[x][y] != NONE) {
                    double p = expectRipe(x, y);
                    if (p > 0.1) options.add(new Option(Kind.EAT, x, y, n, APPETITE * hunger * p * Math.min(taste[bush[x][y]], MAX_ENERGY * hunger) / 45 * fade, routeCost[x][y]));
                }
                int unknown = 0;
                for (int m = 1; m < 5; m++) if (type[x + DX[m]][y + DY[m]] == UNKNOWN) unknown++;
                double gain = unknown > 0 ? 0.7 + 0.1 * unknown : 0.4 * Math.min(1, (now - lastSeen[x][y]) / 600.0);
                if (n > 0 && gain > 0.1) options.add(new Option(Kind.EXPLORE, x, y, n, 3 * curiosity * gain * fade, routeCost[x][y]));
                if (n > 0 && n <= 14 && fear > 0.05 && worthFleeing(x, y, n, before))
                    options.add(new Option(Kind.REFUGE, x, y, n, 0, STEP_COST * n + REFUGE * fear * danger(x, y)));
            }
            options.add(new Option(Kind.REST, px, py, 0, 0, REFUGE * fear * danger(px, py)));
            if (cfg.planning) {
                if (threatNear > 0) rehearseBest();
                for (Option o : options)                      // a little loyalty to the current intention
                    if (before != null && o.kind == before.kind && o.x == before.x && o.y == before.y && o.detour == before.detour && o.kind != Kind.REST) o.score += 0.3;
                chosen = null;
                for (Option o : options) if (chosen == null || o.score > chosen.score) chosen = o;
            } else chosen = nearest();
            if (chosen.kind == Kind.REST && !cfg.imagination && fear < 0.3) chosen = null; // nothing comes to mind: drift
            trace();
        }
        /** Too many places to flee to; consider next door, a few drawn at random, and where I was already going. */
        private boolean worthFleeing(int x, int y, int n, Option before) {
            if (danger(px, py) < 0.02 && threatNear < 0.05) return false;
            return n == 1 || before != null && before.kind == Kind.REFUGE && before.x == x && before.y == y || rng.nextInt(12) == 0;
        }
        /** Act out the most promising options and mark them down by how often they end badly. */
        private void rehearseBest() {
            options.sort((a, b) -> Double.compare(b.score, a.score));
            List<Option> kept = new ArrayList<>(), wants = new ArrayList<>();
            for (Option o : options) {
                boolean want = o.kind == Kind.EAT || o.kind == Kind.EXPLORE;
                if (want && wants.size() >= 10) continue;
                if (want) wants.add(o);
                o.path = pathTo(o);
                kept.add(o);
            }
            walkMap(CAUTION);                                  // the same goals again, by the way that keeps clear of it
            for (Option o : wants) {
                int n = routeSteps[o.x][o.y];
                Option round = new Option(o.kind, o.x, o.y, n, o.benefit * Math.pow(FADE, n - o.steps), 0);
                round.path = pathTo(round);
                round.detour = true;
                boolean differs = n != o.steps;
                for (int i = 0; i < n && !differs; i++) differs = round.path.get(i)[2] != o.path.get(i)[2];
                if (differs) kept.add(round);
            }
            for (Option o : kept) {
                o.risk = rehearse(o.path);
                o.score = o.benefit * (1 - o.risk) - STEP_COST * o.steps - HARM * o.risk;
            }
            options = kept;
        }
        static final double CAUTION = 6, FADE = 0.985;
        static final double UP = 0.10, DOWN = 0.08, MEET = 0.3, CALM = 0.2, EASE = 0.97;   // how fear rises and fades
        static final double RELIEF = 0.05;
        static final double HARM = 4;
        private List<int[]> pathTo(Option o) {
            LinkedList<int[]> path = new LinkedList<>();
            int x = o.x, y = o.y;
            while (x != px || y != py) {
                int m = cameBy[x][y];
                path.addFirst(new int[]{x, y, m});
                x -= DX[m]; y -= DY[m];
            }
            return new ArrayList<>(path);
        }

        /** Without planning: the strongest feeling grabs the nearest thing that answers it. */
        private Option nearest() {
            double alarm = danger(px, py) > 0.05 ? fear : 0;
            Option best = null;
            if (alarm > hunger && alarm > curiosity) {
                for (Option o : options) if (o.steps <= 1 && (o.kind == Kind.REFUGE || o.kind == Kind.REST)
                        && (best == null || danger(o.x, o.y) < danger(best.x, best.y))) best = o;
                return best;
            }
            Kind first = hunger >= curiosity ? Kind.EAT : Kind.EXPLORE, second = first == Kind.EAT ? Kind.EXPLORE : Kind.EAT;
            for (Kind k : new Kind[]{first, second}) {
                for (Option o : options) if (o.kind == k && (k != Kind.EAT || expectRipe(o.x, o.y) > 0.5)
                        && (k != Kind.EXPLORE || o.benefit > 0) && (best == null || o.steps < best.steps)) best = o;
                if (best != null) return best;
            }
            return options.get(options.size() - 1);
        }
        /** Read the chosen route back out of the imagined walk. */
        private void trace() {
            route = new ArrayList<>();
            if (chosen == null) {
                int m = 1 + rng.nextInt(4);
                for (int i = 0; i < 4 && type[px + DX[m]][py + DY[m]] == WALL; i++) m = 1 + m % 4;
                chosen = new Option(Kind.WANDER, px + DX[m], py + DY[m], 1, 0, 0);
                route.add(new int[]{chosen.x, chosen.y, m});
                return;
            }
            route = chosen.path != null ? chosen.path : pathTo(chosen);
        }

        // ---- AXIOM 3: ATTENTION ---------------------------------------
        // The eye covers one patch at a time. Choose the patch most worth knowing about next.
        private void attend() {
            if (!cfg.attention) { gaze = (gaze + 1) % GAZES; Arrays.fill(gazeScore, 0); return; }   // sweeps like a lighthouse
            int bx = px, by = py;
            if (led >= 0) { bx = clamp(px + DX[led]); by = clamp(py + DY[led]); }
            else if (!route.isEmpty()) { bx = route.get(0)[0]; by = route.get(0)[1]; }              // I will be here when I look
            Set<Integer> ahead = new HashSet<>();
            for (int i = 0; i < Math.min(8, route.size()); i++) ahead.add(route.get(i)[0] * N + route.get(i)[1]);
            for (int g = 0; g < GAZES; g++) {
                double s = 0, alarm = 0;
                for (int[] c : patch(g)) {
                    int x = bx + c[0], y = by + c[1];
                    if (x < 0 || y < 0 || x >= N || y >= N) continue;
                    if (!clearLine(bx, by, x, y, (a, b) -> type[a][b] == WALL)) continue;
                    if (type[x][y] == UNKNOWN) s += 0.4 * curiosity;
                    else if (type[x][y] == OPEN) {
                        double stale = Math.min(1, (now - lastSeen[x][y]) / 60.0);
                        s += 0.15 * stale + (ahead.contains(x * N + y) ? 0.4 * stale : 0) + (bush[x][y] != NONE && !ripe[x][y] ? 0.5 * stale : 0);
                    }
                    alarm += threat[x][y] * (2 + 10 * fear);
                }
                // Interest in a place just looked at fades and returns, or the eye would stick. Alarm does not fade.
                gazeScore[g] = s * Math.min(1, (now - lookedAt[g]) / 12.0) + alarm;
            }
            int best = 0;
            for (int g = 1; g < GAZES; g++) if (gazeScore[g] > gazeScore[best]) best = g;
            gaze = best;
            lookedAt[best] = now;
        }
    }

    // ==================================================================
    //  THE LABORATORY: five staged situations, one for each axiom
    // ==================================================================

    /** A staged world. The experimenter can lead the body about; the mind keeps thinking throughout. */
    static final class Lab {
        final World world; final Mind mind; Percept p;
        final Map<Character, int[]> marks = new HashMap<>();

        /** Build from a drawing, turned and mirrored at random so nothing can depend on compass direction. */
        Lab(String[] plan, char start, Config cfg, long seed) {
            Random r = new Random(seed);
            int rows = plan.length, cols = plan[0].length();
            boolean swap = r.nextBoolean(), fx = r.nextBoolean(), fy = r.nextBoolean();
            world = new World(swap ? rows : cols, swap ? cols : rows, r);
            for (int y = 0; y < rows; y++) for (int x = 0; x < cols; x++) {
                int a = fx ? cols - 1 - x : x, b = fy ? rows - 1 - y : y, wx = swap ? b : a, wy = swap ? a : b;
                char c = plan[y].charAt(x);
                world.wall[wx][wy] = c == '#';
                if (c != '#' && c != '.') marks.put(c, new int[]{wx, wy});
            }
            int[] s = marks.get(start); world.ax = s[0]; world.ay = s[1];
            world.hunting = false;
            mind = new Mind(cfg, seed * 13 + 5);
            p = world.sense(0);
        }
        void bush(char mark, int kind) { int[] c = marks.get(mark); world.bush[c[0]][c[1]] = kind; }
        void teachTastes() {
            for (int kind = BERRY; kind <= MELON; kind++) { p.tasted = kind; p.nourishment = World.FOOD[kind]; led(0, world.energy); }
        }
        private final Set<Integer> trodden = new HashSet<>();
        boolean crossed(int x, int y) { return trodden.contains(x * 100 + y); }
        private void led(int move, double energy) {
            trodden.add(world.ax * 100 + world.ay);
            Act a = mind.thinkWhileLed(p, move);
            world.step(new Act(move, false, a.gaze()));
            world.energy = energy; p = world.sense(a.gaze());
        }
        void leadTo(char mark, double energy) {
            int[] g = marks.get(mark);
            while (world.ax != g[0] || world.ay != g[1]) led(world.towards(world.ax, world.ay, g[0], g[1]), energy);
        }
        void hold(int steps, double energy) { for (int i = 0; i < steps; i++) led(0, energy); }
        /** Let the agent act for itself. Returns steps until its first meal, or limit + 1. */
        int release(double energy, int limit) {
            world.energy = energy; p = world.sense(world.lastGaze);
            for (int i = 1; i <= limit; i++) {
                Act a = mind.think(p);
                world.step(a); p = world.sense(a.gaze());
                if (a.eat() && world.meals > 0) return i;
            }
            return limit + 1;
        }
        void placeThreat(char mark) { int[] c = marks.get(mark); world.tx = c[0]; world.ty = c[1]; }
        int stepsTo(char mark) { int[] c = marks.get(mark); return world.distances(c[0], c[1])[world.ax][world.ay]; }
        boolean at(char mark) { int[] c = marks.get(mark); return world.ax == c[0] && world.ay == c[1]; }
    }

    /** PRESENCE. Shown food in one of four rooms, led out of sight to another. Does it go straight back? */
    static boolean testPresence(Config cfg, long seed) {
        String[] plan = {
            "#####################",
            "#.....#.......#.....#",
            "#.1...#.......#...2.#",
            "#...................#",
            "#######...H...#######",
            "#...................#",
            "#.3...#.......#...4.#",
            "#.....#.......#.....#",
            "#####################"};
        Random r = new Random(seed);
        char food = (char) ('1' + r.nextInt(4)), other;
        do other = (char) ('1' + r.nextInt(4)); while (other == food);
        Lab lab = new Lab(plan, food, cfg, seed);
        lab.bush(food, MELON);
        lab.hold(6, 80); lab.leadTo('H', 80); lab.leadTo(other, 80); lab.hold(4, 80);
        int best = lab.stepsTo(food);
        return lab.release(35, 200) <= 1.3 * best + 5;
    }

    /** IMAGINATION. Led from food to start the long way round. Has seen both ends of a passage it has never walked. */
    static boolean testImagination(Config cfg, long seed) {
        String[] plan = {
            "###############",
            "#A...........B#",
            "#.###########.#",
            "#.###########.#",
            "#.###########.#",
            "#.###########.#",
            "#.###########.#",
            "#.###########.#",
            "#.###########.#",
            "#S...........F#",
            "###############"};
        Lab lab = new Lab(plan, 'F', cfg, seed);
        lab.bush('F', MELON);
        lab.hold(20, 80); lab.leadTo('B', 80); lab.leadTo('A', 80); lab.leadTo('S', 80); lab.hold(20, 80);
        int[] f = lab.marks.get('F'), s = lab.marks.get('S');
        if (lab.crossed((f[0] + s[0]) / 2, (f[1] + s[1]) / 2)) throw new AssertionError("led through the passage");
        return lab.release(35, 200) <= 20;                    // the passage is 12 steps, the known way 28
    }

    /** ATTENTION. Body held still in a room while a drowsy threat ambles about. Does the eye stay with it? */
    static boolean testAttention(Config cfg, long seed) {
        String[] plan = new String[15];
        for (int y = 0; y < 15; y++) plan[y] = y == 0 || y == 14 ? "###############" : y == 7 ? "#T.....S......#" : "#.............#";
        Lab lab = new Lab(plan, 'S', cfg, seed);
        int[] t = lab.marks.get('T');
        lab.world.threatPresent = true; lab.world.tx = t[0]; lab.world.ty = t[1];
        lab.hold(30, 80);
        int watched = 0;
        for (int i = 0; i < 60; i++) { lab.hold(1, 80); for (Seen s : lab.p.cells) if (s.threat()) watched++; }
        return watched >= 30;
    }

    /** PLANNING. A near bush and a farther one, shown in both arrangements. Does it go for the better meal each time? */
    static boolean testPlanning(Config cfg, long seed) {
        String[] plan = {
            "#################",
            "#...............#",
            "#...............#",
            "#...N...S......F#",
            "#...............#",
            "#...............#",
            "#################"};
        for (int melonFar = 0; melonFar < 2; melonFar++) {
            Lab lab = new Lab(plan, 'S', cfg, seed);
            lab.bush('N', melonFar == 1 ? BERRY : MELON); lab.bush('F', melonFar == 1 ? MELON : BERRY);
            lab.teachTastes(); lab.hold(48, 80);
            lab.release(45, 60);
            if (!lab.at(melonFar == 1 ? 'F' : 'N')) return false;
        }
        return true;
    }

    /** EMOTION. The same scene met in different moods must lead to different, and sensible, choices. */
    static boolean testEmotion(Config cfg, long seed) {
        String[] pantry = {
            "##################",
            "#.......##.......#",
            "#.......##.......#",
            "#F..S............#",
            "#.......##.......#",
            "#.......##.......#",
            "##################"};
        // Hungry: eat. Well fed: leave the food and go to see what is through the doorway.
        boolean[] ate = new boolean[2];
        for (int full = 0; full < 2; full++) {
            Lab lab = new Lab(pantry, 'S', cfg, seed);
            lab.bush('F', MELON);
            lab.teachTastes(); lab.hold(24, 80);
            ate[full] = lab.release(full == 1 ? 97 : 30, 10) <= 10;
        }
        if (!ate[0] || ate[1]) return false;
        String[] fork = {
            "#################",
            "#A.............B#",
            "#.#############.#",
            "#.#############.#",
            "#.#############.#",
            "#..32T..a.......#",
            "#S......b......F#",
            "#.......c.......#",
            "#################"};
        // A threat sits in the hall on the short way. In one life it has been lunging; in the other it only sat there.
        boolean[] shortWay = new boolean[2];
        for (int lunging = 0; lunging < 2; lunging++) {
            Lab lab = new Lab(fork, 'F', cfg, seed);
            lab.bush('F', MELON);
            lab.teachTastes(); lab.hold(20, 80);
            for (char c : "bSABFbS".toCharArray()) lab.leadTo(c, 80);     // shown both ways round
            lab.hold(20, 80);
            lab.world.threatPresent = true; lab.world.threatFrozen = true;
            lab.placeThreat('T'); lab.hold(30, 80);
            for (int i = 0; i < 8; i++) for (char c : new char[]{'T', '2', '3'}) {
                if (lunging == 1) lab.placeThreat(c);
                lab.hold(1, 80);
            }
            lab.placeThreat('T'); lab.hold(2, 80);           // same place, same map, same hunger in both lives
            lab.world.energy = 50; lab.p = lab.world.sense(lab.world.lastGaze);
            for (int i = 0; i < 60 && lab.world.meals == 0; i++) {
                Act a = lab.mind.think(lab.p); lab.world.step(a); lab.p = lab.world.sense(a.gaze());
                if (lab.at('a') || lab.at('b') || lab.at('c')) shortWay[lunging] = true;
            }
            if (lab.world.meals == 0 && lunging == 0) return false;
        }
        return shortWay[0] && !shortWay[1];
    }

    interface Trial { boolean run(Config cfg, long seed); }

    static void tests(int n, java.util.function.Consumer<String> out) {
        for (java.lang.reflect.Field f : Mind.class.getDeclaredFields())
            if (f.getType() == World.class) throw new AssertionError("the mind has been given the world");
        String[] names = {"presence", "imagination", "attention", "planning", "emotion"};
        String[] what = {"returns to food out of sight", "takes a way never walked", "keeps its eye on a threat",
                "picks the better meal", "same scene, different mood"};
        Trial[] trials = {SyntheticConsciousnessV3::testPresence, SyntheticConsciousnessV3::testImagination,
                SyntheticConsciousnessV3::testAttention, SyntheticConsciousnessV3::testPlanning, SyntheticConsciousnessV3::testEmotion};
        out.accept("Each test run " + n + " times. Figures are the percentage passed.");
        out.accept(String.format("%-42s %8s | %s", "", "intact", "with one axiom switched off"));
        out.accept(String.format("%-42s %8s | %9s %9s %9s %9s %9s", "test", "", "presence", "imagin.", "attention", "planning", "emotion"));
        for (int t = 0; t < 5; t++) {
            Trial trial = trials[t];
            double[] pass = new double[6];
            for (int c = 0; c < 6; c++) {
                String part = c == 0 ? "none" : names[c - 1];
                pass[c] = 100.0 / n * java.util.stream.IntStream.range(0, n).parallel()
                        .filter(s -> trial.run(Config.without(part), 5000 + s)).count();
            }
            StringBuilder b = new StringBuilder(String.format("%-42s %7.0f%% |", names[t] + ": " + what[t], pass[0]));
            for (int c = 1; c < 6; c++) b.append(String.format(c - 1 == t ? "    [%3.0f%%]" : "     %3.0f%% ", pass[c]));
            out.accept(b.toString());
        }
        out.accept("[ ] marks the axiom under test. It should pass intact and fail there.");
    }

    // ==================================================================
    //  LIFETIMES IN RANDOM WORLDS
    // ==================================================================
    static final int LIFESPAN = 3000;

    /** Results of one life: steps lived, meals, strikes, true-vs-believed position error, mean feelings. */
    static double[] life(Config cfg, long seed) {
        World world = World.random(seed);
        Mind mind = new Mind(cfg, seed * 31 + 7);
        int sx = world.ax, sy = world.ay;
        Percept p = world.sense(0);
        double lost = 0, h = 0, f = 0, c = 0; int n = 0;
        while (world.alive() && world.time < LIFESPAN) {
            Act a = mind.think(p);
            if (mind.px - Mind.MID != world.ax - sx || mind.py - Mind.MID != world.ay - sy) lost++;
            h += mind.hunger; f += mind.fear; c += mind.curiosity; n++;
            world.step(a);
            p = world.sense(a.gaze());
        }
        return new double[]{world.time, world.time >= LIFESPAN ? 1 : 0, world.meals * 1000.0 / world.time,
                world.strikes * 1000.0 / world.time, lost / n, h / n, f / n, c / n};
    }

    static void experiment(int worlds, long firstSeed, java.util.function.Consumer<String> out) {
        String[] parts = {"none", "presence", "imagination", "attention", "planning", "emotion",
                "hunger", "fear", "curiosity", "self-correction", "threat forecast"};
        out.accept(String.format("Lifetimes in %d random worlds (each life capped at %d steps)", worlds, LIFESPAN));
        out.accept(String.format("%-20s %-14s %-10s %-24s %-9s %-10s %s", "switched off", "mean lifetime", "survived",
                "difference (std error)", "meals/k", "strikes/k", "misplaced"));
        double[] full = null;
        for (int i = 0; i < parts.length; i++) {
            if (i == 6) out.accept("  -- finer parts --");
            double[] m = new double[8], life = new double[worlds];
            final String part = parts[i];
            double[][] all = java.util.stream.IntStream.range(0, worlds).parallel()
                    .mapToObj(s -> life(Config.without(part), firstSeed + s)).toArray(double[][]::new);
            for (int s = 0; s < worlds; s++) {
                double[] r = all[s];
                life[s] = r[0];
                for (int k = 0; k < 8; k++) m[k] += r[k] / worlds;
            }
            if (full == null) full = life;
            double d = 0, v = 0;
            for (int s = 0; s < worlds; s++) d += (life[s] - full[s]) / worlds;
            for (int s = 0; s < worlds; s++) v += Math.pow(life[s] - full[s] - d, 2);
            double se = Math.sqrt(v / Math.max(1, worlds - 1) / worlds);
            out.accept(String.format("%-20s %-14.0f %-10s %-24s %-9.1f %-10.1f %.1f%%", i == 0 ? "nothing (intact)" : parts[i], m[0],
                    String.format("%.0f%%", 100 * m[1]), i == 0 ? "" : String.format("%+.0f (%.0f)", d, se), m[2], m[3], 100 * m[4]));
        }
    }

    // ==================================================================
    //  THE WINDOW
    //  Left: the world. Right: the world in its head, drawn only from the Mind.
    // ==================================================================
    static final Color INK = new Color(0x10141C), PANEL = new Color(0x171D28), TEXT = new Color(0xD6DEEA), DIM = new Color(0x8794A8),
            WALL_C = new Color(0x55627A), AGENT = new Color(0x5FD0E6), MELON_C = new Color(0x6CCB6A), BERRY_C = new Color(0xC58BEA),
            THREAT_C = new Color(0xF0645A), ROUTE_C = new Color(0xF2C14E);
    static final int CELL = 24, COLS = 25, ROWS = 17;
    static final Font SMALL = new Font(Font.SANS_SERIF, Font.PLAIN, 12), BOLD = new Font(Font.SANS_SERIF, Font.BOLD, 13);

    static final class Window extends JFrame {
        final Config cfg = new Config();
        World world; Mind mind; Act next;
        long seed = 1;
        final WorldView worldView = new WorldView();
        final MindView mindView = new MindView();
        final Readout readout = new Readout();
        final JLabel status = new JLabel(" ");
        final javax.swing.Timer timer = new javax.swing.Timer(120, e -> tick());
        final JButton run = new JButton("Run");
        JTextArea report;

        Window() {
            super("Synthetic Consciousness V3 - Aleksander's five axioms");
            setDefaultCloseOperation(EXIT_ON_CLOSE);
            JPanel views = new JPanel(new GridLayout(1, 2, 8, 0));
            views.setBackground(INK);
            views.add(titled("The world as it is", worldView));
            views.add(titled("The world in its head", mindView));
            JPanel south = new JPanel(new BorderLayout());
            south.setBackground(INK);
            south.add(readout, BorderLayout.CENTER);
            south.add(controls(), BorderLayout.SOUTH);
            JPanel all = new JPanel(new BorderLayout(0, 6));
            all.setBackground(INK);
            all.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
            all.add(views, BorderLayout.CENTER);
            all.add(south, BorderLayout.SOUTH);
            setContentPane(all);
            newWorld();
            pack();
            setLocationRelativeTo(null);
        }
        private JComponent titled(String t, JComponent c) {
            JLabel l = new JLabel(t); l.setForeground(TEXT); l.setFont(BOLD); l.setBorder(BorderFactory.createEmptyBorder(0, 2, 4, 0));
            JPanel p = new JPanel(new BorderLayout()); p.setBackground(INK); p.add(l, BorderLayout.NORTH); p.add(c, BorderLayout.CENTER);
            return p;
        }
        private JComponent controls() {
            JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
            bar.setBackground(INK);
            run.addActionListener(e -> { if (timer.isRunning()) timer.stop(); else timer.start(); run.setText(timer.isRunning() ? "Pause" : "Run"); });
            JButton step = new JButton("Step"), fresh = new JButton("New world"), again = new JButton("Same world again"), test = new JButton("Run the tests");
            step.addActionListener(e -> tick());
            fresh.addActionListener(e -> { seed++; newWorld(); });
            again.addActionListener(e -> newWorld());
            test.addActionListener(e -> showTests());
            JSlider speed = new JSlider(1, 60, 8);
            speed.setBackground(INK); speed.setPreferredSize(new Dimension(110, 22));
            speed.addChangeListener(e -> timer.setDelay(1000 / speed.getValue()));
            JLabel sp = new JLabel("Speed"); sp.setForeground(DIM); sp.setFont(SMALL);
            for (JComponent c : new JComponent[]{run, step, again, fresh, sp, speed}) bar.add(c);
            JLabel ax = new JLabel("   Axioms:"); ax.setForeground(DIM); ax.setFont(SMALL); bar.add(ax);
            for (String a : new String[]{"presence", "imagination", "attention", "planning", "emotion"}) {
                JCheckBox box = new JCheckBox(a, true);
                box.setBackground(INK); box.setForeground(TEXT); box.setFont(SMALL);
                box.addActionListener(e -> { cfg.set(a, box.isSelected()); repaint(); });
                bar.add(box);
            }
            bar.add(test);
            return bar;
        }
        void newWorld() {
            world = World.random(seed);
            mind = new Mind(cfg, seed * 31 + 7);
            next = mind.think(world.sense(0));
            repaint();
        }
        /** One step of life. The body does what the mind last chose; the mind takes in the result and chooses again. */
        void tick() {
            if (!world.alive()) { timer.stop(); run.setText("Run"); return; }
            world.step(next);
            next = mind.think(world.sense(next.gaze()));
            repaint();
        }
        private void showTests() {
            if (report == null) report = new JTextArea(12, 104);
            report.setText(""); report.setEditable(false); report.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
            JDialog d = new JDialog(this, "One test per axiom, switched on and off");
            d.add(new JScrollPane(report)); d.pack(); d.setLocationRelativeTo(this); d.setVisible(true);
            Thread t = new Thread(() -> tests(40, line -> SwingUtilities.invokeLater(() -> report.append(line + "\n"))));
            t.setDaemon(true); t.start();
        }

        // ---- the world as it is ----
        final class WorldView extends JPanel {
            WorldView() { setBackground(PANEL); setPreferredSize(new Dimension(COLS * CELL, ROWS * CELL)); }
            @Override protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                Graphics2D g = smooth(g0);
                for (int x = 0; x < world.w; x++) for (int y = 0; y < world.h; y++) {
                    ground(g, x, y, world.wall[x][y], world.floor[x][y], 1f);
                    if (world.bush[x][y] != NONE) bush(g, x, y, world.bush[x][y], world.regrow[x][y] == 0, 1f);
                }
                g.setColor(new Color(0x40FFFFFF, true));
                for (int[] c : patch(world.lastGaze)) {
                    int x = world.ax + c[0], y = world.ay + c[1];
                    if (x >= 0 && y >= 0 && x < world.w && y < world.h && world.canSee(world.ax, world.ay, x, y)) g.fillRect(x * CELL, y * CELL, CELL, CELL);
                }
                if (world.threatPresent) threat(g, world.tx, world.ty, world.hunting && world.rest == 0);
                agent(g, world.ax, world.ay);
                String s = String.format("step %d    energy %.0f    meals %d    strikes %d    threat is %s", world.time, Math.max(0, world.energy),
                        world.meals, world.strikes, !world.hunting ? "drowsy" : world.rest > 0 ? "backing off" : "hunting");
                caption(g, s);
                if (!world.alive()) banner(g, "Died at step " + world.time);
            }
        }

        // ---- the world in its head: every mark here is read from the mind that is steering ----
        final class MindView extends JPanel {
            MindView() { setBackground(PANEL); setPreferredSize(new Dimension(COLS * CELL, ROWS * CELL)); }
            @Override protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                Graphics2D g = smooth(g0);
                // The mind has its own coordinates. Fit whatever it knows into the panel.
                int spanX = mind.maxX - mind.minX + 1, spanY = mind.maxY - mind.minY + 1;
                double k = Math.min(1, Math.min((double) COLS / spanX, (double) ROWS / spanY));
                g.translate((COLS * CELL - spanX * CELL * k) / 2, (ROWS * CELL - spanY * CELL * k) / 2);
                g.scale(k, k);
                g.translate(-mind.minX * CELL, -mind.minY * CELL);
                for (int x = mind.minX; x <= mind.maxX; x++) for (int y = mind.minY; y <= mind.maxY; y++) {
                    if (mind.type[x][y] == Mind.UNKNOWN) continue;
                    float fresh = (float) Math.max(0.3, 1 - (mind.now - mind.lastSeen[x][y]) / 400.0);
                    ground(g, x, y, mind.type[x][y] == Mind.WALL, mind.floor[x][y], fresh);
                    if (mind.bush[x][y] != NONE) bush(g, x, y, mind.bush[x][y], mind.ripe[x][y], fresh);
                    double t = mind.threat[x][y];
                    if (t > 0.002) {
                        g.setColor(new Color(240, 100, 90, (int) Math.min(230, 40 + 900 * t)));
                        g.fillRect(x * CELL, y * CELL, CELL, CELL);
                    }
                }
                if (mind.threatInView) for (int x = mind.minX; x <= mind.maxX; x++) for (int y = mind.minY; y <= mind.maxY; y++) if (mind.threat[x][y] == 1) threat(g, x, y, mind.fear > 0.5);
                g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(ROUTE_C);
                int x0 = mind.px, y0 = mind.py;
                for (int[] c : mind.route) { g.drawLine(mid(x0), mid(y0), mid(c[0]), mid(c[1])); x0 = c[0]; y0 = c[1]; }
                if (!mind.route.isEmpty()) g.drawOval(mid(x0) - 7, mid(y0) - 7, 14, 14);
                agent(g, mind.px, mind.py);
                g.setTransform(((Graphics2D) g0).getTransform());
                caption(smooth(g0), cfg.presence ? "yellow: chosen route    red haze: where it thinks the threat may be    faded: not seen lately"
                        : "presence is off: it holds only this instant");
            }
        }

        // ---- what each axiom is doing, in the numbers the decision used ----
        final class Readout extends JPanel {
            Readout() { setBackground(PANEL); setPreferredSize(new Dimension(COLS * CELL * 2 + 8, 172)); }
            private Graphics2D g;
            private void line(int x, int y, Color c, String s) { g.setColor(c); g.drawString(s, x, y); }
            private void head(int x, String s, boolean on) { g.setFont(BOLD); line(x, 22, on ? ROUTE_C : DIM, on ? s : s + " (off)"); g.setFont(SMALL); }
            private void bar(int x, int y, String name, double v, Color c) {
                line(x, y, TEXT, name);
                g.setColor(INK); g.fillRect(x + 62, y - 10, 110, 11);
                g.setColor(c); g.fillRect(x + 62, y - 10, (int) (110 * v), 11);
                line(x + 178, y, DIM, String.format("%.2f", v));
            }
            @Override protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                g = smooth(g0); g.setFont(SMALL);
                int a = 14;
                head(a, "1 Presence", cfg.presence);
                line(a, 44, TEXT, mind.known + " cells known");
                line(a, 62, TEXT, String.format("believes it is at %+d, %+d", mind.px - Mind.MID, mind.py - Mind.MID));
                line(a, 80, DIM, "from where it woke");
                line(a, 98, TEXT, mind.corrections + " slips noticed");
                int b = 192;
                head(b, "2 Imagination", cfg.imagination);
                line(b, 44, TEXT, mind.options.size() + " futures imagined");
                line(b, 62, TEXT, mind.threatNear > 0 ? "rehearsed against the threat" : "no threat near enough");
                line(b, 80, DIM, mind.threatNear > 0 ? String.format("(%.0f%% sure it is close)", 100 * Math.min(1, mind.threatNear)) : "to rehearse against");
                int c = 372;
                head(c, "3 Attention", cfg.attention);
                line(c, 44, TEXT, cfg.attention ? "eye chosen by interest" : "eye sweeps round blindly");
                double top = 1e-9; for (double v : mind.gazeScore) top = Math.max(top, v);
                for (int i = 0; i < GAZES; i++) {
                    int x = c + 48 + LOOK[i][0] * 7, y = 104 + LOOK[i][1] * 7;
                    int v = cfg.attention ? (int) (200 * Math.max(0, mind.gazeScore[i]) / top) : 0;
                    g.setColor(new Color(95, 208, 230, 25 + v)); g.fillRect(x, y, 18, 18);
                    if (i == mind.gaze) { g.setColor(ROUTE_C); g.setStroke(new BasicStroke(2f)); g.drawRect(x, y, 18, 18); }
                }
                g.setColor(AGENT); g.fillOval(c + 52, 108, 10, 10);
                int d = 548;
                head(d, "4 Planning", cfg.planning);
                if (mind.chosen != null) {
                    List<Mind.Option> o = new ArrayList<>(mind.options);
                    o.sort((p, q) -> Double.compare(q.score, p.score));
                    line(d, 44, DIM, "option"); line(d + 170, 44, DIM, "benefit"); line(d + 230, 44, DIM, "steps"); line(d + 278, 44, DIM, "risk"); line(d + 326, 44, DIM, "score");
                    int row = 0;
                    boolean shown = false;
                    for (Mind.Option p : o) {
                        if (row == 5 || row == 4 && !shown && p != mind.chosen) continue;
                        boolean is = p == mind.chosen; shown |= is;
                        Color k = is ? ROUTE_C : TEXT; int y = 63 + 19 * row++;
                        line(d, y, k, (is ? "> " : "   ") + describe(p));
                        line(d + 170, y, k, String.format("%.1f", p.benefit)); line(d + 230, y, k, "" + p.steps);
                        line(d + 278, y, k, String.format("%.0f%%", 100 * p.risk)); line(d + 326, y, k, String.format("%.1f", p.score).replace("-0.0", "0.0"));
                    }
                    if (!cfg.planning) line(d, 163, DIM, "takes the nearest answer to the strongest feeling, whatever its score");
                }
                int e = 936;
                head(e, "5 Emotion", cfg.emotion);
                bar(e, 48, "hunger", mind.hunger, MELON_C);
                bar(e, 72, "fear", mind.fear, THREAT_C);
                bar(e, 96, "curiosity", mind.curiosity, AGENT);
                line(e, 120, DIM, cfg.emotion ? "each one changes what it chooses" : "frozen at fixed values");
            }
            private String describe(Mind.Option p) {
                String s = switch (p.kind) {
                    case EAT -> "eat " + (mind.bush[p.x][p.y] == MELON ? "melon" : "berry");
                    case EXPLORE -> "explore"; case REFUGE -> "flee"; case REST -> "rest here"; case WANDER -> "drift";
                };
                return s + (p.detour ? ", going round" : "");
            }
        }

        // ---- shared drawing ----
        private static Graphics2D smooth(Graphics g) {
            Graphics2D h = (Graphics2D) g.create();
            h.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            h.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            return h;
        }
        private static int mid(int v) { return v * CELL + CELL / 2; }
        private static Color fade(Color c, float f) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (255 * f)); }
        private static void ground(Graphics2D g, int x, int y, boolean wall, int floor, float f) {
            g.setColor(fade(wall ? WALL_C : new Color(0x1F2735 + floor * 0x030404), f));
            g.fillRect(x * CELL, y * CELL, CELL, CELL);
        }
        private static void bush(Graphics2D g, int x, int y, int kind, boolean ripe, float f) {
            int r = kind == MELON ? 8 : 5;
            g.setColor(fade(kind == MELON ? MELON_C : BERRY_C, f));
            if (ripe) g.fillOval(mid(x) - r, mid(y) - r, 2 * r, 2 * r);
            else { g.setStroke(new BasicStroke(1.5f)); g.drawOval(mid(x) - r, mid(y) - r, 2 * r, 2 * r); }
        }
        private static void threat(Graphics2D g, int x, int y, boolean fierce) {
            Polygon p = new Polygon(new int[]{mid(x), mid(x) + 10, mid(x) - 10}, new int[]{mid(y) - 10, mid(y) + 8, mid(y) + 8}, 3);
            g.setColor(fierce ? THREAT_C : THREAT_C.darker().darker()); g.fill(p);
            g.setStroke(new BasicStroke(1.5f)); g.setColor(THREAT_C); g.draw(p);
        }
        private static void agent(Graphics2D g, int x, int y) {
            g.setColor(AGENT); g.fillOval(mid(x) - 9, mid(y) - 9, 18, 18);
            g.setColor(INK); g.fillOval(mid(x) - 3, mid(y) - 3, 6, 6);
        }
        private static void caption(Graphics2D g, String s) {
            g.setFont(SMALL); g.setColor(new Color(0xD810141C, true)); g.fillRect(0, ROWS * CELL - 20, COLS * CELL, 20);
            g.setColor(TEXT); g.drawString(s, 8, ROWS * CELL - 6);
        }
        private static void banner(Graphics2D g, String s) {
            g.setFont(BOLD.deriveFont(22f)); int w = g.getFontMetrics().stringWidth(s);
            g.setColor(INK); g.fillRect((COLS * CELL - w) / 2 - 16, ROWS * CELL / 2 - 26, w + 32, 40);
            g.setColor(THREAT_C); g.drawString(s, (COLS * CELL - w) / 2, ROWS * CELL / 2 + 2);
        }
    }


    public static void main(String[] args) {
        String mode = args.length == 0 ? "window" : args[0];
        switch (mode) {
            case "experiment" -> experiment(args.length > 1 ? Integer.parseInt(args[1]) : 100, args.length > 2 ? Long.parseLong(args[2]) : 900000, System.out::println);
            case "test" -> tests(args.length > 1 ? Integer.parseInt(args[1]) : 100, System.out::println);
            case "window" -> SwingUtilities.invokeLater(() -> new Window().setVisible(true));
            default -> System.out.println("Use: test, experiment, or nothing for the window");
        }
    }
}
