# Compilatore e opzioni
CC      = gcc
CFLAGS  = -std=c11 -Wall -Wextra -pthread -D_POSIX_C_SOURCE=200809L
LDFLAGS = -pthread

# Tutti i file .c nella cartella src, e i rispettivi .o
SRC = $(wildcard src/*.c)
OBJ = $(SRC:.c=.o)

# Regola principale: l'eseguibile "server" dipende da tutti i .o
server: $(OBJ)
	$(CC) $(OBJ) -o $@ $(LDFLAGS)

# Regola generica: come ottenere un .o dal corrispondente .c
%.o: %.c
	$(CC) $(CFLAGS) -c $< -o $@

# Pulizia: cancella i file generati
clean:
	rm -f server $(OBJ)

.PHONY: clean