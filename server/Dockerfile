# Immagine di partenza: Linux con il compilatore gcc già installato
FROM gcc:13

# Cartella di lavoro dentro il container
WORKDIR /app

# Copia i file della cartella server/ dentro /app
COPY . .

# Compila il server dentro il container
RUN make clean && make

# Documenta che il server usa la porta 5000
EXPOSE 5000

# Comando eseguito all'avvio del container
CMD ["./server"]