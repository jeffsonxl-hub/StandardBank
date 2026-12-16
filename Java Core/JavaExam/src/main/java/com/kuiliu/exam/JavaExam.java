package com.kuiliu.exam;

import java.util.*;

public class JavaExam {
    public static void main(String[] args) {
//        int[] nums = new int[]{3, 2, 4,6,8};
//        int target = 11;
//        int[] rt = twoSum_new(nums, target);
//        System.out.println(Arrays.toString(rt));
//        String s = "pwwkew";
//        int i = lengthOfLongestSubstring(s);
//        System.out.println(i);
        String[] s =new String[] {"dog", "racecar", "car"};
        String prefix = longestCommonPrefix(s);
        System.out.println(prefix);


    }

    public static int[] twoSum(int[] nums, int target) {
        int[] rt = new int[0];
        int len = nums.length;
        for (int i = 0 ; i < len; i++){
            for (int j = i+1;j < len; j++){
                if (nums[i] + nums[j] == target){
                    return new int[]{i,j};
                }
            }
        }
        return rt;
    }

    public static int[] twoSum_new(int[] nums, int target) {
        HashMap<Integer, Integer> map = new HashMap<>();
        for (int i = 0; i < nums.length; i++){
            int complement = target - nums[i];
            if (map.get(complement) != null){
                return new int[]{map.get(complement), i};
            }
            map.put(nums[i],i);
        }
        return new int[]{};
    }

    public static int lengthOfLongestSubstring(String s) {
        int maxLength = 0;
        for (int i = 0; i < s.length(); i++) {
            String current = "";
            for (int j = i; j < s.length(); j++) {
                char ch = s.charAt(j);
                if (current.indexOf(ch) != -1){
                    break;
                }
                current = current + ch;
                maxLength = Math.max(current.length(), maxLength);
            }
        }
        return maxLength;
    }

    public static boolean isPalindrome(int x) {
        String s = String.valueOf(Math.abs(x));
        int left = 0, right = s.length() - 1;
        while(left < right){
            if(s.charAt(left) != s.charAt(right)) {
                return false;
            }
            left++;
            right--;
        }
        return true;
    }

    public static void reverseString(char[] s) {
        int left = 0, right = s.length - 1;
        while (left < right){
            char temp = s[left];
            s[left] = s[right];
            s[right] = temp;
            left++;
            right--;
        }
    }

    public static <len> boolean isPalindrome(String s) {
        //conver s to lowcase and remove all punctuation
        String compareS = s.toLowerCase().replaceAll("[^a-zA-Z0-9]","");
        //compare chars from both side
        int len = compareS.length();
        int left = 0, right = len - 1;
        while(left < right){
            if(compareS.charAt(left) != compareS.charAt(right)){
                return false;
            }
            left++;
            right--;
        }
        return true;
    }

    public static String longestCommonPrefix(String[] strs) {
        String prefix = strs[0];
        for (int i = 1; i < strs.length; i++) {
            while (!strs[i].startsWith(prefix)) {
                prefix = prefix.substring(0, prefix.length() - 1);
            }
        }
        return prefix;
    }

    public static boolean isAnagram(String s, String t){
        char[] a = s.toCharArray();
        char[] b = t.toCharArray();
        Arrays.sort(a);
        Arrays.sort(b);
        return Arrays.equals(a,b);
    }

    public static int firstUniqChar(String s) {
        char[] chars = s.toCharArray();
        for (int i = 0; i < chars.length; i++) {
            if (s.indexOf(chars[i]) == s.lastIndexOf(chars[i]))
                return i;
        }
        return -1;
    }


    public static void moveZeros(int[] nums){
        int idx = 0;
        for (int i = 0 ; i < nums.length ; i++){
            if (nums[i] != 0){
                nums[idx] =  nums[i];
                idx++;
            }
        }
        for (int i = idx; i < nums.length; i++){
            nums[i] = 0;
        }
    }


    public static int removeDuplicates(int[] nums) {
        int idx = 1;
        int temp = nums[0];

        for (int i = 1; i < nums.length; i++) {
            if (nums[i] != temp) {
                nums[idx] = nums[i];
                temp = nums[i];
                idx++;
            }
        }

        return idx;
    }


    public static boolean containsDuplicate(int[] nums) {
        Set<Integer> set = new HashSet<>();
        for (int num : nums) {
            set.add(num);
        }
        return nums.length != set.size();
    }
}
