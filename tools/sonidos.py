"""Genera los efectos de sonido de la app (res/raw)."""
import math, random, struct, sys, wave
R = 44100
random.seed(7)
def save(name, buf, peak=.85):
    m = max(abs(x) for x in buf) or 1
    with wave.open(f"{sys.argv[1]}/{name}.wav", "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(R)
        w.writeframes(b"".join(struct.pack("<h", int(x / m * peak * 32767)) for x in buf))
def add(buf, t, dur, f):
    s = int(t * R)
    for i in range(int(dur * R)):
        if s + i < len(buf): buf[s + i] += f(i / R)
# Giro: bolas chocando contra la jaula, más densas a media vuelta
D = 3.0
b = [0.0] * int(D * R)
t = 0.0
while t < D - .1:
    e = min(1, t / .35) * min(1, (D - t) / .9)
    fr, a = random.uniform(1300, 3600), random.uniform(.25, 1) * (.25 + .75 * e)
    add(b, t, .045, lambda x: a * math.exp(-x * 130) * (math.sin(6.283 * fr * x) + .5 * math.sin(6.283 * fr * 1.53 * x)))
    t += random.expovariate(12 + 50 * e)
save("giro", b, .7)
b = [0.0] * int(.35 * R)
add(b, 0, .35, lambda x: math.exp(-x * 14) * math.sin(6.283 * (420 * x + 500 * x * math.exp(-x * 8))))
add(b, .06, .28, lambda x: .5 * math.exp(-x * 18) * math.sin(6.283 * 1320 * x))
save("bola", b)
b = [0.0] * int(2.4 * R)
for t0, n, d in [(0, 523, .16), (.15, 659, .16), (.3, 784, .16), (.45, 1047, .4), (.8, 784, .16), (.95, 1047, 1.4), (.95, 1319, 1.4), (.95, 1568, 1.4)]:
    add(b, t0, d, lambda x: min(1, x / .012) * math.exp(-x * 1.6) * min(1, (d - x) / .05) * sum(math.sin(6.283 * n * k * x) / k ** 1.4 for k in range(1, 6)))
save("ganador", b)
