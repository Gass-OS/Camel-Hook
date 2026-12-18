#include <errno.h>
#include <stddef.h>

int shmget(int key, size_t size, int shmflg) { errno = ENOSYS; return -1; }
void *shmat(int shmid, const void *shmaddr, int shmflg) { errno = ENOSYS; return (void *)-1; }
int shmdt(const void *shmaddr) { errno = ENOSYS; return -1; }
int shmctl(int shmid, int cmd, void *buf) { errno = ENOSYS; return -1; }
