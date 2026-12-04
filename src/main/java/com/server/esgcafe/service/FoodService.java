package com.server.esgcafe.service;

import com.server.esgcafe.domain.dto.food.*;
import com.server.esgcafe.domain.entity.*;
import com.server.esgcafe.domain.enum_class.ItemType;
import com.server.esgcafe.exception.AppException;
import com.server.esgcafe.exception.ErrorCode;
import com.server.esgcafe.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class FoodService {

    private final UserRepository userRepository;
    private final UserInventoryRepository userInventoryRepository;
    private final KneadingAttemptRepository kneadingAttemptRepository;

    @Transactional(readOnly = true)
    public FoodCheckResponse checkUserCanMakeFood(FoodCheckRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        validateAttemptRequest(request.getNickname(), request.getAttemptNo());

        User user = userRepository.findByNickName(request.getNickname())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        Food food = findBakingFood(user, request.getAttemptNo());
        int doughCount = findInventory(userInventoryRepository.findByUser(user), food, ItemType.DOUGH)
                .map(UserInventory::getCount)
                .orElse(0);

        return new FoodCheckResponse(request.getAttemptNo(), food.getName(), doughCount, doughCount > 0);
    }

    @Transactional
    public FoodUpdateResponse updateUserRewardsAndBread(FoodUpdateRequest request) {
        if (request == null || request.getBreadCount() == null || request.getBreadCount() < 0) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        validateAttemptRequest(request.getNickname(), request.getAttemptNo());

        User user = userRepository.findByNickNameForUpdate(request.getNickname())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        Food food = findBakingFood(user, request.getAttemptNo());
        List<UserInventory> inventory = userInventoryRepository.findByUserForUpdate(user);
        UserInventory dough = findInventory(inventory, food, ItemType.DOUGH).orElse(null);
        UserInventory bread = findInventory(inventory, food, ItemType.FOOD).orElse(null);
        int doughCount = dough == null ? 0 : dough.getCount();
        int breadCount = bread == null ? 0 : bread.getCount();
        int madeCount = request.getBreadCount();

        if (madeCount > doughCount) {
            throw new AppException(ErrorCode.INSUFFICIENT_DOUGH);
        }
        if (madeCount > Integer.MAX_VALUE - breadCount) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        if (madeCount > 0) {
            dough.subtractInventoryCount(madeCount);
            if (bread == null) {
                userInventoryRepository.save(UserInventory.builder()
                        .user(user)
                        .foodOrIngredientNo(food.getFoodNo())
                        .itemType(ItemType.FOOD)
                        .count(madeCount)
                        .build());
            } else {
                bread.addInventoryCount(madeCount);
            }
        }

        log.info("🍞 굽기 결과 저장 - userNo: {}, attemptNo: {}, foodNo: {}, 차감: {}, 지급: {}",
                user.getUserNo(), request.getAttemptNo(), food.getFoodNo(), madeCount, madeCount);
        return new FoodUpdateResponse(true, LocalDateTime.now(), request.getAttemptNo(), food.getName(),
                madeCount, doughCount - madeCount, breadCount + madeCount);
    }

    private Food findBakingFood(User user, Long attemptNo) {
        KneadingAttempt attempt = kneadingAttemptRepository.findByAttemptNoAndUser(attemptNo, user)
                .orElseThrow(() -> new AppException(ErrorCode.KNEADING_ATTEMPT_NOT_FOUND));
        if (attempt.getGrade() == null) {
            throw new AppException(ErrorCode.KNEADING_ATTEMPT_NOT_COMPLETED);
        }
        return attempt.getFood();
    }

    private Optional<UserInventory> findInventory(List<UserInventory> inventory, Food food, ItemType itemType) {
        return inventory.stream()
                .filter(item -> item.getItemType() == itemType
                        && food.getFoodNo().equals(item.getFoodOrIngredientNo()))
                .findFirst();
    }

    private void validateAttemptRequest(String nickname, Long attemptNo) {
        if (nickname == null || nickname.isBlank() || attemptNo == null || attemptNo <= 0) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
    }
}
