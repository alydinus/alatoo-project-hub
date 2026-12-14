package kg.alatoo.hub.user;

import java.util.List;

public record UserPage(List<UserView> items, long total, int page, int size) {
}
