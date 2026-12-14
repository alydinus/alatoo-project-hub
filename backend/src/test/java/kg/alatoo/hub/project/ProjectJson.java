package kg.alatoo.hub.project;

final class ProjectJson {

    private ProjectJson() {
    }

    static String request(ProjectType type, long unitId, String translations, String extra) {
        return "{\"type\": \"" + type.name() + "\", \"year\": 2026, \"unitId\": " + unitId
                + ", \"translations\": " + translations + extra + "}";
    }

    static String ru(String title) {
        return "{\"ru\": {\"title\": \"" + title + "\", \"abstract\": \"Описание\"}}";
    }
}
