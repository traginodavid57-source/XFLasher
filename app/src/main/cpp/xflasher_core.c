#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <fcntl.h>
#include <unistd.h>
#include <errno.h>
#include <sys/ioctl.h>
#include <sys/stat.h>
#include <ctype.h>

#ifndef BLKGETSIZE64
#define BLKGETSIZE64 _IOR(0x12, 114, unsigned long long)
#endif

static int copy_fd(int in, int out, long long total) {
    const size_t BUF = 1 << 20;
    char *buf = (char *)malloc(BUF);
    if (!buf) return -ENOMEM;
    long long written = 0;
    ssize_t n;
    while ((n = read(in, buf, BUF)) > 0) {
        ssize_t off = 0;
        while (off < n) {
            ssize_t w = write(out, buf + off, (size_t)(n - off));
            if (w < 0) {
                if (errno == EINTR) continue;
                int e = errno;
                free(buf);
                return -e;
            }
            off += w;
            written += w;
        }
        printf("PROGRESS %lld %lld\n", written, total);
        fflush(stdout);
    }
    free(buf);
    if (n < 0) return -errno;
    if (fsync(out) != 0) return -errno;
    return 0;
}

static long long block_size_of(int fd) {
    unsigned long long sz = 0;
    if (ioctl(fd, BLKGETSIZE64, &sz) == 0) return (long long)sz;
    off_t end = lseek(fd, 0, SEEK_END);
    if (end > 0) {
        lseek(fd, 0, SEEK_SET);
        return (long long)end;
    }
    return -1;
}

static int ci_find(const unsigned char *hay, size_t hlen, const char *needle, size_t nlen) {
    if (nlen == 0 || hlen < nlen) return 0;
    for (size_t i = 0; i + nlen <= hlen; i++) {
        size_t j = 0;
        for (; j < nlen; j++) {
            if (tolower(hay[i + j]) != tolower((unsigned char)needle[j])) break;
        }
        if (j == nlen) return 1;
    }
    return 0;
}

int main(int argc, char **argv) {
    if (argc < 2) {
        fprintf(stderr, "usage: xflasher_core <flash|backup|blocksize|scan> ...\n");
        return 2;
    }

    if (strcmp(argv[1], "flash") == 0) {
        if (argc < 4) return 2;
        int in = open(argv[2], O_RDONLY);
        if (in < 0) { perror("open src"); return 1; }
        struct stat st;
        long long total = 0;
        if (fstat(in, &st) == 0) total = (long long)st.st_size;
        int out = open(argv[3], O_WRONLY | O_SYNC);
        if (out < 0) { perror("open dst"); close(in); return 1; }
        int r = copy_fd(in, out, total);
        close(in);
        close(out);
        if (r == 0) { printf("DONE\n"); return 0; }
        fprintf(stderr, "ERR %d\n", r);
        return 1;
    }

    if (strcmp(argv[1], "backup") == 0) {
        if (argc < 4) return 2;
        int in = open(argv[2], O_RDONLY);
        if (in < 0) { perror("open block"); return 1; }
        long long total = block_size_of(in);
        if (total <= 0) { fprintf(stderr, "ERR size\n"); close(in); return 1; }
        int out = open(argv[3], O_WRONLY | O_CREAT | O_TRUNC, 0644);
        if (out < 0) { perror("open dst"); close(in); return 1; }
        int r = copy_fd(in, out, total);
        close(in);
        close(out);
        if (r == 0) { printf("DONE\n"); return 0; }
        fprintf(stderr, "ERR %d\n", r);
        return 1;
    }

    if (strcmp(argv[1], "blocksize") == 0) {
        if (argc < 3) return 2;
        int fd = open(argv[2], O_RDONLY);
        if (fd < 0) return 1;
        long long sz = block_size_of(fd);
        close(fd);
        printf("%lld\n", sz);
        return 0;
    }

    if (strcmp(argv[1], "scan") == 0) {
        if (argc < 4) return 2;
        int fd = open(argv[2], O_RDONLY);
        if (fd < 0) return 1;
        const char *pat = argv[3];
        size_t plen = strlen(pat);
        if (plen == 0 || plen > 256) { close(fd); printf("0\n"); return 0; }
        size_t BUF = 1 << 20;
        unsigned char *buf = (unsigned char *)malloc(BUF + plen);
        if (!buf) { close(fd); return 1; }
        long long limit = 32LL * 1024 * 1024;
        long long readTotal = 0;
        size_t carry = 0;
        int found = 0;
        while (readTotal < limit) {
            size_t toRead = BUF;
            if (limit - readTotal < (long long)toRead) toRead = (size_t)(limit - readTotal);
            ssize_t n = read(fd, buf + carry, toRead);
            if (n <= 0) break;
            size_t total = carry + (size_t)n;
            if (ci_find(buf, total, pat, plen)) { found = 1; break; }
            carry = plen - 1;
            if (carry > total) carry = total;
            memmove(buf, buf + total - carry, carry);
            readTotal += n;
        }
        free(buf);
        close(fd);
        printf("%d\n", found);
        return 0;
    }

    return 2;
}