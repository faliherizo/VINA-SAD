package ca.vinaitsolution.telesoin.domain.interpretation;

/**
 * Degré de préoccupation qu'une synthèse d'aide à l'interprétation attribue à ce qu'elle a lu.
 *
 * <p>Volontairement <strong>distinct de {@code NiveauAlerte}</strong>, et il faut dire pourquoi :
 * une alerte est un fait objectif — une valeur a franchi un seuil publié par le pilotage clinique,
 * une règle s'est déclenchée. Une préoccupation n'est qu'une lecture. Les confondre ferait entrer
 * dans la file d'alertes des éléments qu'aucun seuil n'a produits, et personne ne saurait plus, en
 * regardant la file, ce qui vient d'une règle et ce qui vient d'un modèle de langage.
 *
 * <p>Le vocabulaire est celui de la conduite à tenir, jamais celui du diagnostic : « à évaluer »
 * demande un jugement professionnel, « anormal » le préempterait.
 */
public enum NiveauDePreoccupation {

    /** Rien dans la fenêtre lue n'appelle d'attention particulière. */
    RIEN_A_SIGNALER(0, "Rien à signaler"),
    /** Un élément mérite d'être suivi au prochain contact, sans rien changer d'ici là. */
    A_SURVEILLER(1, "À surveiller"),
    /** Un élément appelle un jugement professionnel dans les prochains jours. */
    A_EVALUER(2, "À évaluer"),
    /** Un élément appelle un jugement professionnel sans attendre le prochain contact prévu. */
    A_EVALUER_SANS_DELAI(3, "À évaluer sans délai");

    private final int gravite;
    private final String libelle;

    NiveauDePreoccupation(int gravite, String libelle) {
        this.gravite = gravite;
        this.libelle = libelle;
    }

    public int gravite() {
        return gravite;
    }

    public String libelle() {
        return libelle;
    }

    /**
     * Ce niveau appelle-t-il une suite ? Au-delà de la simple surveillance, une synthèse doit dire
     * quoi faire : signaler une préoccupation sans conduite à tenir laisse l'intervenante devant un
     * constat inquiétant et aucune prise.
     */
    public boolean exigeUneConduiteATenir() {
        return gravite >= A_EVALUER.gravite;
    }

    public boolean estPlusPreoccupantQue(NiveauDePreoccupation autre) {
        return gravite > autre.gravite;
    }
}
