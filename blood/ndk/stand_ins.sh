#!/bin/bash
# Without Android's own build kit, a library for the phone can still be linked: it only needs to know the names in the phone's libraries.
# Makes such empty stand-ins and the few start-up pieces in the folder given. With the real kit (ANDROID_NDK_HOME set) none of this is used.
set -e; S="$(cd "$(dirname "$0")" && pwd)"; O=$1; mkdir -p "$O"; T=--target=aarch64-linux-android28
one() { lib=$1; shift; { for s in "$@"; do echo "void $s(void) {}"; done; } > "$O/s_$lib.c"; [ $lib = c ] && echo "extern char **environ; char **environ;" >> "$O/s_c.c"; clang $T -w -fno-builtin -fPIC -shared -nostdlib -Wl,-soname,lib$lib.so "$O/s_$lib.c" -o "$O/lib$lib.so"; }
one GLESv3 $(grep -hoE "GL_APIENTRY gl[A-Za-z0-9]+" /usr/include/GLES3/gl3.h | awk '{print $2}' | sort -u)
one log __android_log_write __android_log_print
one dl dlopen dlsym dlclose dlerror
one m $(for f in acos asin atan atan2 cos sin tan cosh sinh tanh exp exp2 expm1 log log2 log10 log1p pow sqrt cbrt hypot fmod floor ceil round trunc rint nearbyint copysign fma fmin fmax ldexp frexp remainder; do echo $f ${f}f; done)
one c __cxa_finalize __errno _exit _longjmp _setjmp __cxa_atexit __register_atfork close dprintf fcntl free fstat getauxval getpagesize getpid getppid madvise malloc calloc realloc memchr memcpy memmove memcmp memset mmap mprotect munmap nanosleep open openat posix_memalign pthread_key_create pthread_key_delete pthread_getspecific pthread_self pthread_setspecific pthread_mutex_lock pthread_mutex_unlock pthread_mutex_init pthread_mutex_destroy pthread_cond_init pthread_cond_wait pthread_cond_signal pthread_cond_broadcast pthread_cond_timedwait pthread_cond_destroy pthread_create pthread_join pthread_detach pthread_attr_init pthread_attr_destroy pthread_attr_setstacksize pthread_getattr_np pthread_attr_getstack pthread_setname_np pthread_sigmask read write sched_yield sched_getaffinity snprintf syscall strlen strcmp strncmp strchr abort exit getenv clock_gettime clock_nanosleep gettimeofday lseek pread pwrite unlink rename mkdir rmdir stat lstat ftruncate fsync fdatasync readv writev poll sigaction sigaltstack raise kill gettid sysconf prctl getrandom pipe2 dup dup2 dup3 isatty ioctl waitpid fork execve sigemptyset sigaddset sigprocmask
clang $T -w -fno-builtin -fPIC -O2 -c "$S/crtbegin.c" -o "$O/cb.o"; clang $T -w -fno-builtin -fPIC -O2 -c "$S/emutls.c" -o "$O/emutls.o"
${LD_A64:-aarch64-linux-gnu-ld} -r "$O/cb.o" "$O/emutls.o" -o "$O/crtbegin_so.o"; clang $T -w -fPIC -c "$S/crtend.c" -o "$O/crtend_so.o"
cp "$(aarch64-linux-gnu-gcc -print-libgcc-file-name)" "$O/libgcc.a"
