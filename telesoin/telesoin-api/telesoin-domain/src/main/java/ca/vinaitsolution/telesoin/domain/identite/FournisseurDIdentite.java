package ca.vinaitsolution.telesoin.domain.identite;

import java.util.Optional;

/**
 * Fournisseur d'identité externe — port du domaine.
 *
 * <p>Ce port existe pour que la fédération soit une <strong>décision de configuration</strong>, non
 * une reprise de code : c'est la même forme que pour l'assistant et le guide. L'implantation par
 * défaut ne fédère rien et laisse la connexion par mot de passe faire son office.
 *
 * <p>Il ne rend jamais un compte : il rend un <strong>identifiant attesté</strong> par le
 * fournisseur. C'est la plateforme, et elle seule, qui décide si un compte y correspond, quels
 * rôles il porte et de quel établissement il relève. Laisser un fournisseur externe dicter les
 * habilitations reviendrait à confier le contrôle d'accès d'un dossier de santé à un annuaire.
 */
public interface FournisseurDIdentite {

    /** Vrai lorsqu'une fédération est configurée : la connexion par mot de passe reste sinon seule. */
    boolean estConfigure();

    /** Adresse vers laquelle envoyer la personne, avec l'état qui protège du rejeu. */
    String adresseDAutorisation(String etat);

    /**
     * Échange le code d'autorisation contre l'identifiant attesté.
     *
     * @return l'identifiant de connexion attesté, ou vide si l'attestation n'est pas exploitable
     */
    Optional<String> identifiantAtteste(String code, String etat);

    /** Ce qui s'affiche sous le bouton de connexion : à qui l'on confie l'authentification. */
    String libelle();
}
