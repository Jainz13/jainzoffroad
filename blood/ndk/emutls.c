/* thread variables the way Android's compiler asks for them (its own library has the same function) */
#include <stddef.h>
typedef __UINTPTR_TYPE__ uintptr_t;
typedef unsigned int pthread_key_t; typedef struct { int v[10]; } pthread_mutex_t; /* bionic, 64 bit */
extern int pthread_key_create(pthread_key_t *, void (*)(void *)), pthread_setspecific(pthread_key_t, const void *), pthread_mutex_lock(pthread_mutex_t *), pthread_mutex_unlock(pthread_mutex_t *);
extern void *pthread_getspecific(pthread_key_t), *calloc(size_t, size_t), *realloc(void *, size_t), *memcpy(void *, const void *, size_t), *memset(void *, int, size_t); extern int posix_memalign(void **, size_t, size_t); extern void free(void *), abort(void);
struct ctl { size_t size, align; union { uintptr_t index; void *addr; } o; void *tmpl; };
struct arr { uintptr_t n; void *p[]; };
static pthread_mutex_t mu; static pthread_key_t key; static int ready; static uintptr_t count;
static void drop(void *v) { struct arr *a = v; for (uintptr_t i = 0; i < a->n; i++) free(a->p[i]); free(a); }
__attribute__((visibility("hidden"))) void *__emutls_get_address(struct ctl *c) {
    uintptr_t i = __atomic_load_n(&c->o.index, __ATOMIC_ACQUIRE);
    if (!i) { pthread_mutex_lock(&mu); if (!ready) { if (pthread_key_create(&key, drop)) abort(); __atomic_store_n(&ready, 1, __ATOMIC_RELEASE); } i = c->o.index; if (!i) { i = ++count; __atomic_store_n(&c->o.index, i, __ATOMIC_RELEASE); } pthread_mutex_unlock(&mu); }
    struct arr *a = pthread_getspecific(key);
    if (!a || a->n < i) { uintptr_t n = (i + 15) & ~(uintptr_t)15, was = a ? a->n : 0; a = realloc(a, sizeof *a + n * sizeof(void *)); if (!a) abort(); memset(a->p + was, 0, (n - was) * sizeof(void *)); a->n = n; pthread_setspecific(key, a); }
    void *p = a->p[i - 1];
    if (!p) { size_t al = c->align < 16 ? 16 : c->align; if (posix_memalign(&p, al, c->size ? c->size : 1)) abort(); if (c->tmpl) memcpy(p, c->tmpl, c->size); else memset(p, 0, c->size); a->p[i - 1] = p; }
    return p;
}
