/* what every Android library carries: its own handle, so that things registered for unloading find it */
__attribute__((visibility("hidden"))) void *__dso_handle = &__dso_handle;
extern void __cxa_finalize(void *);
__attribute__((visibility("hidden"), destructor)) static void done(void) { __cxa_finalize(&__dso_handle); }
