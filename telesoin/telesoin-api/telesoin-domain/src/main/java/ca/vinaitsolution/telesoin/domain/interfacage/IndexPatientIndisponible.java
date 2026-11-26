package ca.vinaitsolution.telesoin.domain.interfacage;

/**
 * L'index patient n'a pas répondu, ou a refusé l'interrogation (critère 19.9, ADR-0111). Le message dit pourquoi, sans
 * nommer la personne cherchée : l'inscription manuelle reste ouverte.
 */
public class IndexPatientIndisponible extends RuntimeException {

    public IndexPatientIndisponible(String message) {
        super(message);
    }
}
