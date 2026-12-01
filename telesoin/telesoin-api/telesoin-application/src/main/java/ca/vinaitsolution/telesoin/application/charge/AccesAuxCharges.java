package ca.vinaitsolution.telesoin.application.charge;

import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Ce que partagent les cas d'utilisation des charges : permissions, portée d'équipe, calendrier (ADR-0045).
 *
 * <p>Une permission que le rôle limite aux équipes de la personne ne s'exerce que sur ses équipes (FONC-T01) :
 * la charge de travail d'une autre équipe, comme la charge de cas d'un intervenant qui n'en est pas membre,
 * est alors « introuvable » plutôt que « refusée ».
 */
final class AccesAuxCharges {

    static final String TRAVAIL = "charges.travail.consulter";
    static final String CAS = "charges.cas.consulter";
    static final String ATTRIBUER = "charges.cas.attribuer";

    private final SourcesDesCharges sources;

    AccesAuxCharges(SourcesDesCharges sources) {
        this.sources = sources;
    }

    SourcesDesCharges sources() {
        return sources;
    }

    static void exigerLeTravail(ContexteAutorisation contexte) {
        contexte.exigerPermission("charges.travail.consulter", Role.ROLE_TS_PILOTAGE);
    }

    static void exigerLesCas(ContexteAutorisation contexte) {
        contexte.exigerPermission("charges.cas.consulter", Role.ROLE_TS_PILOTAGE);
    }

    static void exigerLAttribution(ContexteAutorisation contexte) {
        contexte.exigerPermission("charges.cas.attribuer", Role.ROLE_TS_PILOTAGE);
    }

    /** Les équipes actives que la permission couvre, par libellé : toutes, ou les siennes si elle est limitée. */
    List<Equipe> equipesCouvertes(ContexteAutorisation contexte, String permission) {
        List<Equipe> actives = sources.ailleurs().organisation().equipes(contexte, null).stream()
                .filter(Equipe::estActive).sorted(Comparator.comparing(Equipe::libelle)).toList();
        if (!contexte.estLimiteeALEquipe(permission)) {
            return actives;
        }
        return actives.stream().filter(equipe -> equipe.membres().contains(contexte.identifiantUtilisateur()))
                .toList();
    }

    /** Les intervenants que la personne peut voir : tous, ou les membres de ses équipes si la permission est limitée. */
    boolean couvreLIntervenant(ContexteAutorisation contexte, String permission, String intervenant) {
        return !contexte.estLimiteeALEquipe(permission) || membresCouverts(contexte, permission).contains(intervenant);
    }

    Set<String> membresCouverts(ContexteAutorisation contexte, String permission) {
        return equipesCouvertes(contexte, permission).stream().flatMap(equipe -> equipe.membres().stream())
                .collect(Collectors.toSet());
    }

    Clock horloge(ContexteAutorisation contexte) {
        return sources.calendrier().horlogeDe(contexte.etablissement());
    }

    UUID nouvelIdentifiant() {
        return sources.identifiants().get();
    }

    static UUID cle(String identifiant, String nature) {
        try {
            return UUID.fromString(identifiant);
        } catch (IllegalArgumentException | NullPointerException malForme) {
            throw new RessourceIntrouvable("refus.application.charge.introuvable",
                    "{{nature}} introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("nature", String.valueOf(nature)),
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
    }
}
