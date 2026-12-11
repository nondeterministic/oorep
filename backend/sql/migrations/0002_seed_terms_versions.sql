-- Migration: 0002_seed_terms_versions.sql
-- Purpose: Seed current published terms/privacy/impressum versions (plain text).
-- Local-first: apply to local DB for development/testing; prod apply is a later final step (see README.md).
-- Notes:
--   - Idempotent via ON CONFLICT (doc_type, version) DO UPDATE.
--   - Content is stored as plain text (HTML stripped from source templates).

BEGIN;

INSERT INTO meta.terms_versions (doc_type, version, title, content_text, content_url, published_at)
VALUES ($terms$privacy_policy_en$terms$, $terms$2021-01-29$terms$, $terms$Privacy policy (EN, cookies page)$terms$, $terms$Privacy policy
 
 
 

 
 We are pleased about your interest in our web site. The
 protection of your privacy is important to us. In the
 following, we will inform you in detail about how we are
 handling your data.
 
 
 Storing of access logs on the server

 
 You can visit our web site without giving out any personal data.
 We are merely storing access meta data in so-called server
 logfiles. These are:
 

 
 Type and version of browser
 Type of operating system
 Referrer URL
 Requested URL
 Hostname of the requesting computer
 Time of day at request
 

 
 This information by itself can not be used to identify a particular
 person. There is also no combination of this information with other
 sources of data. This data is used, if we have reasons to believe
 that our services are being misused in an unlawful manner. After four
 weeks, the collected data is automatically deleted from our servers.
 
 
 Use of cookies

 
 This web site employs three different categories of so-called
 cookies; that is, small text files, which will be saved in your
 browsing device. Some of the employed cookies will
 automatically be deleted after you close your browser (so-called
 session cookies). Others remain on your device and enable us to
 recognise it on your next visit of this web site (so-called
 persistent cookies). You can configure your browser in a way
 that you are being alerted about the transmission of cookies, or
 deny their transmission entirely.
 
 
 
 Cookie category 1: CSRF-protection cookie; to protect the
 web-site and its users from cross-site-request attacks. Does not
 contain any personal data and can in itself not be used to deduce
 the identity of the user. This category of a cookie can be
 suppressed by the user's browser, but is required by the web site
 to provide its basic functionality. Hence, there is currently no
 possibility or option to not transmit this category of a cookie.
 

 
 Cookie category 2: state cookie (persistent); to store
 temporary state information that needs to be preserved by OOREP,
 if the user switches between the OOREP application and static
 HTML pages (e.g., login or register page). Such state includes,
 for example, the information that the user has confirmed the
 initial cookie popup (otherwise it would be presented over and
 over again). Does not contain any personal data and can in itself
 not be used to deduce the identity of the user. This category of
 a cookie can be suppressed by the user's browser, but is required
 by the web site to provide its basic functionality. This cookie
 will be transmitted upon user consent in the cookie dialog.
 
 
 
 Cookie category 3: login cookie (persistent); will only
 be transmitted after the user has registered with this web site
 and logged in using his or her personal username and password.
 This category of a cookie contains the internal user ID, and,
 assuming access to the internal database, could then in theory
 be used to deduce the identity of the user. However, there is
 active protection against this in place in terms of firewalls
 and other security features. This cookie is irrelevant or
 rather: will not be transmitted, unless the user logs in using
 personalised username and password. The basic functionality of
 the web site is given even without transmission and use of this
 category of cookie.
 

 Third-party software, tracker, external fonts and advertisements

 
 This web site currently uses no external analytics software
 (e.g., Google Analytics), so-called trackers, external fonts
 (e.g., Google Fonts). Furthermore, there are no external
 advertisements included in this web site. That is, it is not
 possible that any third-party cookies will be transmitted to the
 user's browsing device by using this web site.
 

 
 Automated decision making and profiling
 

 
 This web site does not employ any automated processes to make decisions on your behalf
 (including profiling), which are legally binding for you or constrain you in such a
 manner.
 

 SSL encryption

 
 In order to protect the integrity of your data in transmission,
 we are using state-of-practice data encryption techniques (e.g.,
 SSL) over HTTPS.
 

 Request stored data, changes to them, and possibilities for contact

 
 Under data protection regulations, you have rights over how your personal information is used by others.
 

 
 
 Right to access:
 You have the right to access the personal information we hold about you. You also have the right
 to get access to this information.
 
 
 Right to rectification:
 If the information we hold about you contains errors, you have the right for it to be corrected.
 
 
 Right to erasure:
 You have the right to request we erase the information we hold about you from our records if you think
 it is no longer required for a certain purpose.
 
 
 Right to restriction:
 If you think your personal information is being used for things it shouldn’t be, you have the right
 to request we stop using it that way.
 
 
 Right to portability:
 There may be times when you want a particular portion of the information we hold about you to be moved
 to a third party or made portable. You have the right to request that from us.
 
 
 Right to freedom of profiling:
 You have the right to not be subjected to automated profiling or decision making processes on this web site
 that would have legally binding consequences for you.
 
 
 Right to objection:
 You have the right to object to us, the web site providers, to the collecting and processing of your
 personal data on the grounds of being subjected to direct marketing campaigns or for reasons, which
 originate from your particular situation. Should you want to make use of your right to objection,
 it is sufficient to write to us an E-Mail to the address given in the impressum of this web site (see
 link at the bottom of this web site).
 
 

 
 In case of breach of conduct in terms of users' privacy rights,
 affected parties have the rights to contact a corresponding
 governing body, the so-called Datenschutzbeauftragte. This body
 is located in the same state as the responsible person of this
 web site (see Impressum). A list of all such governing bodies
 can be found at this link:
 Datenschutzbeauftragte.
 

 
 If we, the web site provider, processes your personal data based on your given permission, you have the right
 to recall said permission for now and in the future.
 

 
 Making use of the aforementioned rights is based on some legal prerequisites. In some cases, the extent to
 which you may execute a certain right may be restricted due to legal exceptions (e.g., Art. 17/3 and Art. 22/2 DSGVO).
 Should you have questions in this regard or wish to execute your rights, please contact us, the web site
 providers, at the given address in the impressum (see link at the bottom of this web site).
 

 Change of our privacy policy

 
 This privacy policy has been put online on January 29, 2021 and is currently valid.
 

 
 We reserve the right to adjust this privacy policy so that it
 always satisfies and adheres to current legal requirements or to
 reflect changes in our service offering. For your renewed visit
 a then new privacy policy may apply.
 

 

 
 
 
 
 Selbe Information auf deutsch$terms$, $terms$/cookies$terms$, $terms$2021-01-29$terms$::timestamptz)
ON CONFLICT (doc_type, version) DO UPDATE SET
  title = EXCLUDED.title,
  content_text = EXCLUDED.content_text,
  content_url = EXCLUDED.content_url,
  published_at = EXCLUDED.published_at;

INSERT INTO meta.terms_versions (doc_type, version, title, content_text, content_url, published_at)
VALUES ($terms$privacy_policy_de$terms$, $terms$2021-01-29$terms$, $terms$Datenschutzerklärung (DE)$terms$, $terms$Datenschutzerklärung
 

 
 
 
 Wir freuen uns über Ihr Interesse an unserer Webseite. Der Schutz
 Ihrer Privatsphäre ist für uns sehr wichtig. Nachstehend
 informieren wir Sie ausführlich über den Umgang mit Ihren Daten.
 
 
 Speicherung von Zugriffsdaten in Server-Logfiles

 
 Sie können unsere Webseiten besuchen, ohne Angaben zu Ihrer
 Person zu machen. Wir speichern lediglich Meta-Zugriffsdaten in
 sogenannten Server-Logfiles. Diese sind:
 
 
 
 Browsertyp/ Browserversion
 verwendetes Betriebssystem
 Referrer URL
 angefragte URL
 Hostname des zugreifenden Rechners
 Uhrzeit der Serveranfrage
 
 
 
 Diese Daten sind nicht bestimmten Personen zuordenbar. Eine
 Zusammenführung dieser Daten mit anderen Datenquellen wird nicht
 vorgenommen. Diese Daten werden nachträglich zur Prüfung
 verwendet, wenn konkrete Anhaltspunkte für eine rechtswidrige
 Nutzung der Internetseite und der zugehörigen Rechner und
 Systeme bekannt werden. Diese Daten werden automatisch nach
 vier Wochen gelöscht.
 
 
 Verwendung von Cookies

 
 Diese Webseite setzt drei verschiedene Kategorien sog. Cookies
 ein. Hierbei handelt es sich um kleine Textdateien, die auf
 Ihrem Endgerät gespeichert werden. Einige der von uns
 verwendeten Cookies werden nach Ende der Browser-Sitzung, also
 nach Schließen Ihres Browsers, wieder gelöscht
 (sog. Sitzungs-Cookies). Andere Cookies verbleiben auf Ihrem
 Endgerät und ermöglichen uns, Ihren Browser beim nächsten Besuch
 wiederzuerkennen (persistente Cookies). Sie können Ihren Browser
 so einstellen, dass Sie über das Setzen von Cookies informiert
 werden und einzeln über deren Annahme entscheiden oder die
 Annahme von Cookies für bestimmte Fälle oder generell
 ausschließen.
 
 
 
 Cookie-Kategorie 1: CSRF-Protection-Cookie; schützt Website
 und seine Benutzer vor Cross-Site-Request-Angriffen. Enthält
 keinerlei persönliche Daten und kann für sich alleine genommen
 nicht dazu verwendet werden, auf die Identität des Benutzers zu
 schließen. Diese Kategorie Cookie kann zwar technisch durch den
 Browser des Benutzers abgelehnt oder unterdrückt werden, wird
 jedoch von der Webseite benötigt, um die Basisfunktionalität
 sicherzustellen. Die Webseite bietet technisch keine Möglichkeit
 oder Einstellung, diese Kategorie Cookie nicht zu übertragen.
 

 
 Cookie-Kategorie 2: Zustands-Cookie (persistent); um
 temporären Zustand zu sichern, falls die Benutzer zwischen der
 OOREP-Applikation und statischen HTML-Seiten hin- und herwechseln
 (z.B. Login- oder Registrierungsseite). Dieser Zustand beinhaltet
 beispielsweise auch die Information, dass der initiale Cookie-Dialog
 bestätigt wurde (ansonsten würde dieser wieder und wieder angezeigt
 werden). Enthält keinerlei persönliche Daten und kann für sich
 alleine genommen nicht dazu verwendet werden, auf die Identität
 des Benutzers zu schließen. Diese Kategorie Cookie kann zwar
 technisch durch den Browser des Benutzers abgelehnt oder
 unterdrückt werden, wird jedoch - wie Kategorie 1 auch - von der
 Webseite benötigt, um die Basisfunktionalität sicherzustellen.
 Diese Art Cookie wird übertragen, sobald der initiale Cookie-Dialog
 bestätigt wird.
 

 
 Cookie-Kategorie 3: Login-Cookie (persistent); wird erst
 gesetzt, wenn die Benutzerin oder der Benutzer sich bei der
 Webseite registriert und danach ordentlich mit ihrem oder seinem
 Benutzernamen und Passwort eingelogged hat. Diese Kategorie
 Cookie enthält die interne Benutzer-Kennung und kann somit, sofern
 man Direktzugriff auf die Datenbank der Webseite bekäme, theoretisch
 verwendet werden, um auf die Identität des Benutzers zu schließen.
 Dies wird aktiv verhindert durch den Einsatz von Firewalls und
 anderer Sicherheitsmaßnahmen. Dieser Cookie ist irrelevant bzw.
 wird nicht übertragen, wenn Sie sich nicht mit Benutzername und
 Passwort bei der Webseite einloggen. Die Basisfunktionalität
 der Webseite ist auch ohne diese Kategorie Cookie gegeben.
 

 Drittanbieter Software, Tracker, externe Schriften und Werbung

 
 Diese Webseite verwendet augenblicklich keinerlei externe
 Analyse-Software (z.B. Google Analytics), sog. Tracker, externe
 Fonts (Schriften; z.B. Google Fonts). Ferner wird keine Werbung
 eingebunden. Das bedeutet, dass keinerlei Drittanbieter-Cookies
 durch die Benutzung der Webseite auf den Computer des Benutzers
 gelangen.
 

 
 Automatisierte Entscheidungen und Profiling
 

 
 Diese Webseite bedient sich keiner automatisierten Prozesse zur Entscheidungsfindung
 (einschließlich Profiling), die rechtliche Wirkung für Sie entfalten oder Sie in ähnlicher Weise
 beeinträchtigen.
 

 SSL-Verschlüsselung

 
 Um die Sicherheit Ihrer Daten bei der Übertragung zu schützen,
 verwenden wir dem aktuellen Stand der Technik entsprechende
 Verschlüsselungsverfahren (z.B. SSL) über HTTPS.
 

 Auskunfts- und Beschwerderecht, Widerruf und Kontaktmöglichkeit

 
 Gemäß anwendbaren Datenschutzgesetzen, haben Sie folgende Rechte:
 

 
 
 Recht auf Zugriff:
 Sie haben das Recht, vom Webseitenbetreiber eine Bestätigung darüber zu verlangen, ob von Ihnen betreffende
 personenbezogene Daten verarbeitet werden; ist dies der Fall, haben Sie das Recht, Zugriff auf diese
 personenbezogenen Daten zu erhalten.
 
 
 Recht auf Berichtigung:
 Sie haben das Recht, von dem Webseitenbetreiber die Berichtigung Sie betreffender unrichtiger
 personenbezogener Daten zu verlangen.
 
 
 Recht auf Löschung:
 Sie haben das Recht, die Löschung Sie betreffender personenbezogener Daten zu verlangen (z.B. wenn
 die Verarbeitung der personenbezgenen Daten für den Zweck, für den sie erhoben wurden, nicht mehr
 erforderlich ist).
 
 
 Recht auf Einschränkung:
 Sie haben das Recht unter bestimmten Voraussetzungen die Einschränkung der Verarbeitung Sie betreffender
 personenbezogener Daten zu verlangen (z.B. wenn Sie die Richtigkeit dieser personenbezogenen Daten bestreiten).
 
 
 Recht auf Übermittlung:
 Sie haben das Recht in bestimmten Fällen die Übermittlung Ihrer personenbezogenen Daten an Sie oder an Dritte
 zu verlangen.
 
 
 Recht auf Freiheit von Profiling:
 Sie haben das Recht, keiner automatisierten Entscheidungsfindung (einschließlich Profiling) unterworfen zu sein,
 die Ihnen gegenüber rechtliche Wirkung entfaltet oder Sie in ähnlicher Weise erheblich beeinträchtigt.
 
 
 Recht auf Widerspruch:
 Sie haben das Recht jederzeit Widerspruch gegen die Verarbeitung Ihrer personenbezogenen Daten durch den
 Webseitenbetreiber einzulegen, und zwar bei Direktwerbung oder aus Gründen, die sich aus Ihrer besonderen
 Situation ergeben, sofern der Webseitenbetreiber Ihre personenbezogenen Daten zur Wahrung seiner berechtigten
 Interessen verarbeitet.
 Möchten Sie von Ihrem Widerrufs- oder Widerspruchsrecht Gebrauch machen, genügt eine E-Mail an die Adresse,
 die im Impressum genannt wird.
 
 

 
 Im Falle datenschutzrechtlicher Verstöße steht den Betroffenen außerdem ein
 Beschwerderecht bei der zuständigen Aufsichtsbehörde zu. Zuständige
 Aufsichtsbehörde in datenschutzrechtlichen Fragen ist der
 Landesdatenschutzbeauftragte des Bundeslandes, in dem der Betreiber
 dieser Website seinen Sitz hat. Eine Liste der Datenschutzbeauftragten
 sowie deren Kontaktdaten können folgendem Link entnommen werden:
 Datenschutzbeauftragte.
 

 
 Sofern wir, die Webseitenbetreiber, Ihre personenbezogenen Daten auf Grundlage einer Einwilligung verarbeiten, haben Sie
 darüber hinaus das Recht, Ihre Einwilligung mit Wirkung für die Zukunft zu widerrufen.
 

 
 Die Ausübung vorstehend genannter Rechte erfordert das Vorliegen bestimmter rechtlicher Voraussetzungen. In
 bestimmten Fällen kann die Ausübung Ihrer Rechte aufgrund gesetzlicher Ausnahmen eingeschränkt sein (z.B. Art.
 17 Abs. 3 und Art. 22 Abs. 2 DSGVO). Sollten Sie in diesem Zusammenhang Fragen haben oder Ihre Rechte ausüben
 wollen, kontaktieren Sie den Webseitenbetreiber unter den im Impressum genannten Kontaktdaten.
 

 Aktualität und Änderung dieser Datenschutzerklärung

 
 Diese Datenschutzerklärung ist aktuell gültig und hat den Stand 29. Januar 2021.
 

 
 Wir behalten uns vor, diese Datenschutzerklärung anzupassen,
 damit sie stets den aktuellen rechtlichen Anforderungen
 entspricht oder um Änderungen unserer Leistungen in der
 Datenschutzerklärung umzusetzen, z.B. bei der Einführung neuer
 Services. Für Ihren erneuten Besuch gälte dann die neue
 Datenschutzerklärung.
 

 

 
 
 
 
 Same information in English$terms$, $terms$/datenschutz$terms$, $terms$2021-01-29$terms$::timestamptz)
ON CONFLICT (doc_type, version) DO UPDATE SET
  title = EXCLUDED.title,
  content_text = EXCLUDED.content_text,
  content_url = EXCLUDED.content_url,
  published_at = EXCLUDED.published_at;

INSERT INTO meta.terms_versions (doc_type, version, title, content_text, content_url, published_at)
VALUES ($terms$impressum$terms$, $terms$2026-12-05$terms$, $terms$Impressum (DE)$terms$, $terms$Impressum
 

 
 
 Angaben gemäß Paragraph 5 Telemediengesetz (TMG):
 Inhaltlicher Verantwortlicher:
 

 
 Andreas Bauer
 Veilchenstr. 3
 86438 Kissing
 Deutschland
 

 
 Homepage: Andreas Bauer
 E-Mail: info@oorep.com
 

 
 Laut eines Urteils des Gerichtshof der Europäischen
 Gemeinschaften Aktenzeichen C-298/07 ist die Angabe einer
 Telefonnummer für eine schnelle Kontaktaufnahme zum Anbieter
 nicht notwendig, wenn andere adäquate
 Möglichkeiten zur Kontaktaufnahme und -abwicklung gegeben
 sind.
 

 
 Da wir der permanenten Spam-Telefonanrufe überdrüssig
 sind und diese Webseite(n) derzeit ohnehin nicht-kommerziellen
 Charakter hat, machen wir von dieser Möglichkeit Gebrauch.
 Obige E-Mail-Adresse ist eine solche Möglichkeit. Sollte es
 nötig sein, werden wir auf Anfrage einen nichtelektronischen
 Kommunikationsweg zur Verfügung stellen, der die Aufrechterhaltung
 einer effizienten Kommunikation ermöglicht.
 

 
 Hinweis: OOREP ist kostenfreie Software, dessen
 Quell-Code unter der GPL-Lizenz veröffentlicht wurde
 (s.a. öffentliches
 git-Repository).
 Es findet aktuell keinerlei kommerzielle Verwertung dieser Webseite statt.
 

 Haftungshinweis

 
 Als Diensteanbieter sind wir gemäß § 7 Abs.1 TMG für eigene
 Inhalte auf diesen Seiten nach den allgemeinen Gesetzen
 verantwortlich. Nach §§ 8 bis 10 TMG sind wir als
 Diensteanbieter jedoch nicht verpflichtet, übermittelte oder
 gespeicherte fremde Informationen zu überwachen oder nach
 Umständen zu forschen, die auf eine rechtswidrige Tätigkeit
 hinweisen. Verpflichtungen zur Entfernung oder Sperrung der
 Nutzung von Informationen nach den allgemeinen Gesetzen
 bleiben hiervon unberührt. Eine diesbezügliche Haftung ist
 jedoch erst ab dem Zeitpunkt der Kenntnis einer konkreten
 Rechtsverletzung möglich. Bei Bekanntwerden von
 entsprechenden Rechtsverletzungen werden wir diese Inhalte
 umgehend entfernen
 

 
 Unser Angebot enthält Links zu externen Webseiten Dritter,
 auf deren Inhalte wir keinen Einfluss haben. Deshalb können
 wir für diese fremden Inhalte auch keine Gewähr
 übernehmen. Für die Inhalte der verlinkten Seiten ist stets
 der jeweilige Anbieter oder Betreiber der Seiten
 verantwortlich. Die verlinkten Seiten wurden zum Zeitpunkt
 der Verlinkung auf mögliche Rechtsverstöße
 überprüft. Rechtswidrige Inhalte waren zum Zeitpunkt der
 Verlinkung nicht erkennbar. Eine permanente inhaltliche
 Kontrolle der verlinkten Seiten ist jedoch ohne konkrete
 Anhaltspunkte einer Rechtsverletzung nicht zumutbar. Bei
 Bekanntwerden von Rechtsverletzungen werden wir derartige
 Links umgehend entfernen.
 

 Urheberrecht

 
 Die durch die Seitenbetreiber erstellten Inhalte und Werke auf diesen
 Seiten unterliegen dem deutschen Urheberrecht. Die Vervielfältigung,
 Bearbeitung, Verbreitung und jede Art der Verwertung außerhalb der
 Grenzen des Urheberrechtes bedürfen der schriftlichen Zustimmung des
 jeweiligen Autors bzw. Erstellers. Downloads und Kopien dieser Seite
 sind nur für den privaten, nicht kommerziellen Gebrauch gestattet.
 Soweit die Inhalte auf dieser Seite nicht vom Betreiber erstellt
 wurden, werden die Urheberrechte Dritter beachtet. Insbesondere werden
 Inhalte Dritter als solche gekennzeichnet. Sollten Sie trotzdem auf
 eine Urheberrechtsverletzung aufmerksam werden, bitten wir um einen
 entsprechenden Hinweis. Bei Bekanntwerden von Rechtsverletzungen
 werden wir derartige Inhalte umgehend entfernen.
 

 Bildnachweise

 
 Hahnemann Büste: Extrahiert aus einem Bild der Büste von David d'Angers (1788-1856)
 Wassertropfen: Pixabay
 Apotheke: Pixabay
 Englische Fahne: Iconfinder
 Laptop: WebStockReview
 Vimeo-Logo: Extrahiert aus und verwendet in Übereinstimmung mit den Vimeo Brand Guidelines
 

 
 Soweit nicht anders angegeben, wurden die restlichen Bilder von
 uns selbst erstellt und unterliegen folglich keinen weiteren
 Urheberrechten.
 

 Bibliotheken und Schriften von Drittanbietern

 
 Diese Webseite verwendet Bibliotheken und Schriften von Drittanbietern,
 die nicht Teil von OOREP selbst bzw. dessen git-Repository sind. Im Einzelnen
 sind das:
 

 
 AOS
 (v2.3.4, Copyright Michal Sajnog, MIT-License)
 bootstrap
 (v4.3.1, Copyright 2011-2018 The Bootstrap Authors, MIT-License)
 bootswatch
 (v4.3.1, Copyright 2014-2021 Thomas Park, MIT-License)
 jquery
 (v3.5.1, Copyright JS Foundation and other contributors, MIT-License)
 Open Iconic font
 (v1.1.1, MIT- and Open-Font-Licenses)
 Open Sans font
 (Copyright Steve Matteson, Apache-License)
 Linux Libertine Display font
 (Copyright Philipp H. Poll, MIT- or GPL-License)
 

 
 All diese Bibliotheken und Schriften werden lokal auf dieser Webseite
 eingebunden, so dass keine Verbindung zu weiteren Rechnern im Internet
 aufgebaut werden muss oder zusätzliche Cookies o.ä., deren Ursprung
 nicht diese Webseite selbst ist, auf den Rechner des Benutzers gelangen.
 

 Repertorien und Materia Medicas

 
 Obwohl OOREP freie Software im Sinne der GPL darstellt, behalten
 wir uns das Recht vor, nicht alle Repertorien und Materia Medicas, die in dieser
 Server-Installation von OOREP zum Einsatz kommen, ebenfalls frei
 verfügbar zu machen, zumal auch nicht alle Repertorien und Materia Medicas selbst
 frei verfügbar sind und individuellen Urheberrechten
 unterliegen. Im Einzelnen verwendet die Installation von OOREP
 auf diesem Server die folgenden Repertorien und Materia Medicas:
 

 

 atama: Repertorium der AtamA-Software (abgeleitet-->
 kent). Copyright Anahata Software. Verwendet-->
 
 -->

 allen: H. C. Allen: Keynotes and Characteristics of some of the Leading Remedies of the Materia Medica,
 Boericke & Tafel, New York (1899).

 allentf: T. F. Allen: The Encyclopedia of Pure Materia Medica,
 Boericke & Tafel, New York (1874).

 boen [in Entwicklung]: T. F. Allen: Boenninghausen's
 Therapeutic Pocket Book, The Hahnemann Publishing House, Philadelphia (1891).

 boericke: W. Boericke: Pocket Manual of Homoeopathic Materia Medica,
 Boericke & Runyon, New York (1906).

 bogboen: C. M. Boger: Boenninghausen's
 Characteristics and Repertory, Parkersburg, W. Va. (1905).

 boger: C. M. Boger: General Analysis (ca. 1931).

 bogsk: C. M. Boger: A Synoptic Key of the Materia Medica,
 2nd ed., Parkersburg, W. Va. (1916).

 bogsk-de: Übersetzung von bogsk durch Naturheilpraxis Maier (2020).
 Verwendet mit freundlicher Genehmigung von Andreas Maier.
 

 clarke: J. H. Clarke: A Dictionary of Practical Materia Medica,
 The Homeopathic Publishing Company, London (1902).

-->
J. H. Clarke: Repertory of Remedies for Toothache (xxtrahiert aus J. H. Clarkes The Prescriber (3rd ed., 1899) von Sylvain Cazalet),-->
online (2003).-->
-->
 
 cowpert: Der klinische Index aus A. C. Cowperthwaites Text-Book of Materia Medica and Therapeutics,
 Gross & Delbridge, Chicago (1891).

 cowpert-de: Übersetzung des klinischen Indexes aus A. C. Cowperthwaites Text-Book of Materia Medica and Therapeutics (John B. Delbridge & Son, 1905)
 durch Naturheilpraxis Maier (2021).
 Verwendet mit freundlicher Genehmigung von Andreas Maier.
 

 
 dorcsi-de: M. Dorcsi: Symptomenverzeichnis, Hahnemann Institut, Greifenberg (2018).
 Verwendet mit freundlicher Genehmigung von Reinhard Rosé.
 

 hering: C. B. Kneer: Repertory of Hering's Guiding Symptoms of our
 Materia Medica, F. A. Davis Co. für den Nachlass von Constantine Hering, Philadelphia (1896).

 
 heringc: C. Hering: Condensed Materia Medica, 4th ed., Boericke & Tafel, Philadelphia (1894).
 

 
 heringc-de: C. Hering: Kurzgefasste Arzneimittellehre (Übersetzung von heringc), Hahnemann Institut, Greifenberg (2017).
 Verwendet mit freundlicher Genehmigung von Reinhard Rosé.
 

 kent: J. T. Kent: Repertory of the Homoeopathic Materia Medica,
 6th ed., Examiner Printing House, Lancaster, Pa. (1897).

 kent-de: Übersetzung von kent durch Bildungswerk für
 therapeutische Berufe/Joscha
 Körschgen. Veröffentlicht unter der GPL v3 Lizenz
 als Teil des
 "Forks"
 von Vladimir Polonys OpenRep-Software (2012).

 publicum: Repertorium v0.5 der OpenRep-Software (abgeleitet
 von kent). Veröffentlicht von Vladimir Polony,
 Stupy 24, Banska Bystrica, Slowakei unter der GPL v3
 Lizenz (2008).

 robasif: H. A. Roberts: Sensations as if - Repertory of Subjective Symptoms,
 Formur Intl. (1937).

 tylercold: M. L. Tyler: Miniature repertory of the common cold
 aus Pointers to the Common Remedies, British Homeopathic Association (1934).

 

 
 Soweit nicht anders angegeben, wurden diese Bücher
 eigenständig aus den Originalquellen bzw. im Internet
 verfügbaren Scans, PDFs, etc. nach bestem Wissen und Gewissen
 extrahiert. Für etwaige Fehler und Unsauberkeiten übernehmen wir
 keinerlei Verantwortung. Auf Rückmeldungen diesbezgl. werden wir
 sobald als möglich versuchen zu reagieren, um etwaige Fehler zu
 beheben.$terms$, $terms$/impressum$terms$, $terms$2026-12-05$terms$::timestamptz)
ON CONFLICT (doc_type, version) DO UPDATE SET
  title = EXCLUDED.title,
  content_text = EXCLUDED.content_text,
  content_url = EXCLUDED.content_url,
  published_at = EXCLUDED.published_at;

COMMIT;
