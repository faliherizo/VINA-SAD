package ca.vinaitsolution.telesoin.domain.journal;

/** Désaccord entre un témoin externe et le journal tel qu'il est en base. */
public record EcartDAncrage(long rang, Motif motif) {

    public enum Motif {
        EMPREINTE_DIFFERENTE("La chaîne a été réécrite : à ce rang, l'empreinte n'est plus celle que le coffre atteste."),
        ENTREES_DISPARUES("Des entrées ont disparu : le coffre atteste un rang que le journal n'atteint plus.");

        private final String libelle;

        Motif(String libelle) {
            this.libelle = libelle;
        }

        public String libelle() {
            return libelle;
        }
    }
}
