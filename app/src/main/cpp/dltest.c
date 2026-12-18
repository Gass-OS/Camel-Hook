#include <dlfcn.h>
#include <stdio.h>
int main(int argc, char **argv) {
    if (argc < 2) return 1;
    void *h = dlopen(argv[1], RTLD_NOW);
    printf("%s\n", h ? "OK" : dlerror());
    return h ? 0 : 1;
}
