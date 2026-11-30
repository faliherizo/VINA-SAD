package ca.vinaitsolution.telesoin.domain.demarrage;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import ca.vinaitsolution.telesoin.domain.suivi.ProtocoleDuSuivi;
import java.util.List;
import java.util.Optional;

/**
 * Le verdict du contrôle sur une ligne du fichier de démarrage (critère 19.13, ADR-0128) : ce qu'elle ferait, ou
 * pourquoi elle ne fera rien.
 *
 * @param numero  numéro de la ligne dans le tableur
 * @param issue   ce que devient la personne
 * @param suivi   ce que devient son suivi
 * @param identite l'identité lue, si la ligne est lisible
 * @param suiviDemande le suivi que la ligne demande, s'il y en a un
 * @param usager  la fiche du registre rapprochée, si la personne y est déjà
 * @param raison  le motif d'un refus ou d'un arbitrage, en français
 * @param ecarts  les champs où la fiche du registre diffère du fichier (identité divergente)
 */
public record LigneControlee(int numero, IssueDeLigne issue, IssueDuSuivi suivi, Usager.Identite identite,
                             SuiviDemande suiviDemande, IdentifiantUsager usager, String raison,
                             List<String> ecarts) {

    /**
     * Le suivi demandé par une ligne : l'équipe responsable et, pour un télésuivi, le protocole publié dans sa
     * version. Sans protocole, c'est une prise en charge (ADR-0166).
     *
     * @param protocole protocole de télésurveillance, ou {@code null} pour une prise en charge seule
     */
    public record SuiviDemande(ProtocoleDuSuivi protocole, IdentifiantEquipe equipe) {

        public Optional<ProtocoleDuSuivi> protocoleDuSuivi() {
            return Optional.ofNullable(protocole);
        }
    }

    public LigneControlee {
        ecarts = ecarts == null ? List.of() : List.copyOf(ecarts);
    }

    static LigneControlee refusee(int numero, String raison) {
        return new LigneControlee(numero, IssueDeLigne.REFUSEE, IssueDuSuivi.AUCUN, null, null, null, raison, List.of());
    }
}
