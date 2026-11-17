package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import java.util.List;
import java.util.Optional;

/**
 * Port du <strong>dossier clinique informatisé</strong> de l'Établissement.
 *
 * <p>Il est interrogé, jamais modifié. Le dossier clinique est le registre de référence de
 * l'Établissement : une plateforme de télésuivi y puise l'identité des personnes qu'elle suit, et
 * n'a aucune raison d'y écrire — une correction d'identité se fait dans le système qui en a la
 * responsabilité, faute de quoi deux systèmes se contredisent et personne ne sait lequel croire.
 *
 * <p>Le port ne dit rien du protocole employé. L'adaptateur interroge FHIR R4 lorsqu'un point
 * d'accès est configuré ; à défaut, il sert un annuaire de démonstration, de sorte que la fonction
 * s'exerce dès l'installation sans dépendre d'un raccordement qui, lui, relève de l'implantation.
 */
public interface AnnuaireDossierClinique {

    /** Recherche par nom, prénom ou numéro d'assurance maladie. Liste vide si rien ne correspond. */
    List<Usager.Identite> rechercher(String terme);

    /** Identité exacte d'une personne, par son numéro d'assurance maladie. */
    Optional<Usager.Identite> parNam(NumeroAssuranceMaladie nam);

    /**
     * Libellé de la source, affiché à l'équipe et consigné au journal.
     *
     * <p>Il importe qu'une intervenante sache si elle consulte le dossier clinique réel ou un
     * annuaire de démonstration : rapatrier une identité fictive dans un dossier de suivi réel
     * serait une erreur difficile à défaire.
     */
    String libelleSource();
}
