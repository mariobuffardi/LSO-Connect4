# Compilatore e opzioni
CC      = gcc
# -MMD -MP: generano i file .d, che dicono a make quali .h usa ogni .c
# (così, se cambia un .h, i .c che lo includono vengono ricompilati)
CFLAGS  = -std=c11 -Wall -Wextra -pthread -D_POSIX_C_SOURCE=200809L -MMD -MP
LDFLAGS = -pthread

# Tutti i file .c nella cartella src, e i rispettivi .o
SRC = $(wildcard src/*.c)
OBJ = $(SRC:.c=.o)
DEP = $(OBJ:.o=.d)

# Regola principale: l'eseguibile "server" dipende da tutti i .o
server: $(OBJ)
	$(CC) $(OBJ) -o $@ $(LDFLAGS)

# Regola generica: come ottenere un .o dal corrispondente .c
%.o: %.c
	$(CC) $(CFLAGS) -c $< -o $@

# Prove delle regole di gioco (gioco.c), senza avviare il server
test: test/test_gioco.c src/gioco.c src/gioco.h
	$(CC) -std=c11 -Wall -Wextra test/test_gioco.c src/gioco.c -o test_gioco
	./test_gioco

# Pulizia: cancella i file generati
clean:
	rm -f server test_gioco $(OBJ) $(DEP)

# Include le dipendenze dai .h (il - ignora i .d che ancora non esistono)
-include $(DEP)

.PHONY: clean test