package ca.vinaitsolution.telesoin.application.travaux;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.ContactsDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContacts;
import ca.vinaitsolution.telesoin.domain.travaux.AvisDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.CourrierDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.DepotFenetresDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.FenetreDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.MessageDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.RegistreDesAvisDeTravaux;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Doublures en mémoire des ports des travaux planifiés (ADR-0187). */
final class TravauxEnMemoire {

    private TravauxEnMemoire() {
    }

    static final class Fenetres implements DepotFenetresDeTravaux {
        private final Map<UUID, FenetreDeTravaux> fenetres = new LinkedHashMap<>();

        @Override
        public List<FenetreDeTravaux> toutes() {
            return fenetres.values().stream()
                    .sorted(Comparator.comparing((FenetreDeTravaux f) -> f.annonce().plage().debut()).reversed())
                    .toList();
        }

        @Override
        public Optional<FenetreDeTravaux> parIdentifiant(UUID identifiant) {
            return Optional.ofNullable(fenetres.get(identifiant));
        }

        @Override
        public void enregistrer(FenetreDeTravaux fenetre) {
            fenetres.put(fenetre.identifiant(), fenetre);
        }
    }

    static final class Avis implements RegistreDesAvisDeTravaux {
        final List<AvisDeTravaux> consignes = new ArrayList<>();

        @Override
        public void consigner(List<AvisDeTravaux> avis) {
            consignes.addAll(avis);
        }

        @Override
        public List<AvisDeTravaux> de(UUID fenetre) {
            return consignes.stream().filter(avis -> avis.fenetre().equals(fenetre)).toList();
        }
    }

    /** Un relais qui refuse les courriels donnés, et garde ceux qu'il accepte. */
    static final class Courrier implements CourrierDesTravaux {
        final List<MessageDeTravaux> envoyes = new ArrayList<>();
        private final boolean disponible;
        private final Set<String> refuses;

        Courrier(boolean disponible, Set<String> refuses) {
            this.disponible = disponible;
            this.refuses = refuses;
        }

        @Override
        public boolean estDisponible() {
            return disponible;
        }

        @Override
        public boolean envoyer(MessageDeTravaux message) {
            if (refuses.contains(message.destinataire().courriel())) {
                return false;
            }
            envoyes.add(message);
            return true;
        }
    }

    static final class Contacts implements DepotContacts {
        private final Map<IdentifiantEtablissement, ContactsDeLEtablissement> parEtablissement = new HashMap<>();

        @Override
        public ContactsDeLEtablissement de(IdentifiantEtablissement etablissement) {
            return parEtablissement.getOrDefault(etablissement, ContactsDeLEtablissement.aucun(etablissement));
        }

        @Override
        public void enregistrer(ContactsDeLEtablissement contacts) {
            parEtablissement.put(contacts.etablissement(), contacts);
        }
    }
}
