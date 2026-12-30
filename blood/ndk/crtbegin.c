/* what every Android library carries: its own handle, so that things registered for unloading find it */
__attribute__((visibility("hidden"))) void *__dso_handle = &__dso_handle;
extern void __cxa_finalize(void *);
__attribute__((visibility("hidden"), destructor)) static void done(void) { __cxa_finalize(&__dso_handle); }
/* Android's own library has no atexit: every library brings one that remembers whose it is */
extern int __cxa_atexit(void (*)(void *), void *, void *);
__attribute__((visibility("hidden"))) int atexit(void (*f)(void)) { return __cxa_atexit((void (*)(void *))f, 0, &__dso_handle); }
extern int __register_atfork(void (*)(void), void (*)(void), void (*)(void), void *);
__attribute__((visibility("hidden"))) int pthread_atfork(void (*a)(void), void (*b)(void), void (*c)(void)) { return __register_atfork(a, b, c, &__dso_handle); }
