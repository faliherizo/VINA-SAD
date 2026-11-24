package ca.vinaitsolution.telesoin.domain.tournee;

/**
 * Le service rendu a encore changé entre la lecture de l'écran de réconciliation et la décision d'appliquer
 * (critère 6.9 du Devis, ADR-0084) : appliquer la saisie maintenant écraserait ce que l'équipe n'a pas vu. Rien
 * n'est appliqué; l'écran relit l'état et la personne décide à nouveau (409).
 */
public class EtatChangeDepuisLaLecture extends RuntimeException {

    public EtatChangeDepuisLaLecture(String message) {
        super(message);
    }
}
